-- ============================================================================
-- 07_verificacion_repartidores.sql
-- Módulo de verificación de repartidores Jagoo:
--   - Campo estado_verificacion y motivo_verificacion en public.profiles
--   - Tabla public.documentos_repartidor (cedula, licencia, matricula)
--   - Tabla public.mensajes_verificacion con Realtime y RLS estricto
--   - Bucket privado 'driver-documents' en Supabase Storage (sin URLs públicas)
--   - Bloqueo en BD/RLS/RPCs para que ningún repartidor no activo se conecte
--     ni reciba/acepte pedidos aunque intente saltarse la app
--   - RPCs de administración (aprobar, corregir, activar, rechazar, suspender, reactivar)
-- ============================================================================

-- 1. Columnas en public.profiles
ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS estado_verificacion text NOT NULL DEFAULT 'pendiente',
  ADD COLUMN IF NOT EXISTS motivo_verificacion text;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint
    WHERE conname = 'profiles_estado_verificacion_check'
  ) THEN
    ALTER TABLE public.profiles
      ADD CONSTRAINT profiles_estado_verificacion_check
      CHECK (estado_verificacion IN (
        'pendiente', 'en_revision', 'correccion', 'activo', 'rechazado', 'suspendido'
      ));
  END IF;
END $$;

-- Mantener activos a los repartidores que ya operaban antes de esta migración
UPDATE public.profiles
SET estado_verificacion = 'activo'
WHERE role = 'repartidor'
  AND COALESCE(is_active, true) = true
  AND estado_verificacion = 'pendiente';

-- 2. Tabla public.documentos_repartidor
CREATE TABLE IF NOT EXISTS public.documentos_repartidor (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  repartidor_id  uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  tipo           text NOT NULL CHECK (tipo IN ('cedula', 'licencia', 'matricula')),
  ruta_storage   text NOT NULL,
  estado         text NOT NULL DEFAULT 'subido' CHECK (estado IN ('subido', 'aprobado', 'correccion')),
  mensaje_admin  text,
  actualizado_en timestamptz NOT NULL DEFAULT now(),
  UNIQUE (repartidor_id, tipo)
);

ALTER TABLE public.documentos_repartidor ENABLE ROW LEVEL SECURITY;

CREATE INDEX IF NOT EXISTS idx_documentos_repartidor_driver
  ON public.documentos_repartidor (repartidor_id, tipo);

CREATE INDEX IF NOT EXISTS idx_profiles_driver_verif
  ON public.profiles (role, estado_verificacion)
  WHERE role = 'repartidor';

-- 3. Tabla public.mensajes_verificacion
CREATE TABLE IF NOT EXISTS public.mensajes_verificacion (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  repartidor_id  uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  documento_tipo text CHECK (documento_tipo IS NULL OR documento_tipo IN ('cedula', 'licencia', 'matricula')),
  autor          text NOT NULL CHECK (autor IN ('admin', 'repartidor')),
  tipo           text NOT NULL CHECK (tipo IN ('texto_admin', 'aviso_resubida')),
  contenido      text NOT NULL,
  leido          boolean NOT NULL DEFAULT false,
  creado_en      timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.mensajes_verificacion ENABLE ROW LEVEL SECURITY;

CREATE INDEX IF NOT EXISTS idx_mensajes_verificacion_driver_fecha
  ON public.mensajes_verificacion (repartidor_id, creado_en DESC);

CREATE INDEX IF NOT EXISTS idx_mensajes_verificacion_no_leidos
  ON public.mensajes_verificacion (repartidor_id, autor, leido)
  WHERE leido = false;

-- 4. Bucket privado en Supabase Storage (sin acceso público; fotos sensibles)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
  'driver-documents',
  'driver-documents',
  false,
  5242880,
  ARRAY['image/jpeg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO UPDATE
SET public = false,
    file_size_limit = 5242880,
    allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp'];

-- Políticas Storage para driver-documents:
--   - Repartidor: solo sube, actualiza y lee su carpeta <auth.uid()>/
--   - Admin: lee todos los documentos (mediante signed URLs cortas)
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_policies
    WHERE schemaname = 'storage' AND tablename = 'objects' AND policyname = 'driver_docs_insert_own'
  ) THEN
    CREATE POLICY driver_docs_insert_own ON storage.objects
      FOR INSERT TO authenticated
      WITH CHECK (
        bucket_id = 'driver-documents'
        AND (storage.foldername(name))[1] = auth.uid()::text
        AND public.get_my_role() = 'repartidor'
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies
    WHERE schemaname = 'storage' AND tablename = 'objects' AND policyname = 'driver_docs_update_own'
  ) THEN
    CREATE POLICY driver_docs_update_own ON storage.objects
      FOR UPDATE TO authenticated
      USING (
        bucket_id = 'driver-documents'
        AND (storage.foldername(name))[1] = auth.uid()::text
        AND public.get_my_role() = 'repartidor'
      )
      WITH CHECK (
        bucket_id = 'driver-documents'
        AND (storage.foldername(name))[1] = auth.uid()::text
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies
    WHERE schemaname = 'storage' AND tablename = 'objects' AND policyname = 'driver_docs_select_own_or_admin'
  ) THEN
    CREATE POLICY driver_docs_select_own_or_admin ON storage.objects
      FOR SELECT TO authenticated
      USING (
        bucket_id = 'driver-documents'
        AND (
          public.get_my_role() = 'admin'
          OR (storage.foldername(name))[1] = auth.uid()::text
        )
      );
  END IF;
END $$;

-- 5. Políticas RLS en public.documentos_repartidor
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'documentos_repartidor' AND policyname = 'doc_rep_select'
  ) THEN
    CREATE POLICY doc_rep_select ON public.documentos_repartidor
      FOR SELECT USING (
        repartidor_id = auth.uid() OR public.get_my_role() = 'admin'
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'documentos_repartidor' AND policyname = 'doc_rep_insert_own'
  ) THEN
    CREATE POLICY doc_rep_insert_own ON public.documentos_repartidor
      FOR INSERT WITH CHECK (
        repartidor_id = auth.uid()
        AND public.get_my_role() = 'repartidor'
        AND estado = 'subido'
        AND left(ruta_storage, length(auth.uid()::text) + 1) = auth.uid()::text || '/'
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'documentos_repartidor' AND policyname = 'doc_rep_update_own'
  ) THEN
    CREATE POLICY doc_rep_update_own ON public.documentos_repartidor
      FOR UPDATE USING (
        repartidor_id = auth.uid()
        AND public.get_my_role() = 'repartidor'
        AND estado <> 'aprobado'
      ) WITH CHECK (
        repartidor_id = auth.uid()
        AND estado = 'subido'
        AND left(ruta_storage, length(auth.uid()::text) + 1) = auth.uid()::text || '/'
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'documentos_repartidor' AND policyname = 'doc_rep_admin_update'
  ) THEN
    CREATE POLICY doc_rep_admin_update ON public.documentos_repartidor
      FOR UPDATE USING (public.get_my_role() = 'admin');
  END IF;
END $$;

-- 6. Políticas RLS en public.mensajes_verificacion
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'mensajes_verificacion' AND policyname = 'msg_verif_select'
  ) THEN
    CREATE POLICY msg_verif_select ON public.mensajes_verificacion
      FOR SELECT USING (
        repartidor_id = auth.uid() OR public.get_my_role() = 'admin'
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'mensajes_verificacion' AND policyname = 'msg_verif_insert_admin'
  ) THEN
    CREATE POLICY msg_verif_insert_admin ON public.mensajes_verificacion
      FOR INSERT WITH CHECK (
        public.get_my_role() = 'admin'
        AND autor = 'admin'
        AND tipo = 'texto_admin'
        AND EXISTS (
          SELECT 1 FROM public.profiles p
          WHERE p.id = mensajes_verificacion.repartidor_id
            AND p.estado_verificacion IN ('pendiente', 'en_revision', 'correccion')
        )
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'mensajes_verificacion' AND policyname = 'msg_verif_insert_driver_fixed'
  ) THEN
    CREATE POLICY msg_verif_insert_driver_fixed ON public.mensajes_verificacion
      FOR INSERT WITH CHECK (
        repartidor_id = auth.uid()
        AND public.get_my_role() = 'repartidor'
        AND autor = 'repartidor'
        AND tipo = 'aviso_resubida'
        AND contenido = 'Ya lo subí, revise'
        AND EXISTS (
          SELECT 1 FROM public.profiles p
          WHERE p.id = auth.uid()
            AND p.estado_verificacion IN ('pendiente', 'en_revision', 'correccion')
        )
      );
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_policies WHERE schemaname = 'public' AND tablename = 'mensajes_verificacion' AND policyname = 'msg_verif_update_read'
  ) THEN
    CREATE POLICY msg_verif_update_read ON public.mensajes_verificacion
      FOR UPDATE USING (
        public.get_my_role() = 'admin'
        OR (repartidor_id = auth.uid() AND autor = 'admin')
      );
  END IF;
END $$;

-- Habilitar Realtime en mensajes_verificacion y documentos_repartidor
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'mensajes_verificacion'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.mensajes_verificacion;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'documentos_repartidor'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.documentos_repartidor;
  END IF;
END $$;

-- 7. Trigger: al subir los 3 documentos (cedula, licencia, matricula), pasar a en_revision
CREATE OR REPLACE FUNCTION public.trg_sync_driver_docs_to_review()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_total_docs int;
  v_pending_fix int;
  v_curr_status text;
BEGIN
  NEW.actualizado_en := now();

  SELECT estado_verificacion INTO v_curr_status
  FROM public.profiles
  WHERE id = NEW.repartidor_id;

  IF v_curr_status IN ('pendiente', 'correccion') AND NEW.estado = 'subido' THEN
    SELECT
      count(*) FILTER (WHERE tipo IN ('cedula', 'licencia', 'matricula')),
      count(*) FILTER (WHERE estado = 'correccion')
    INTO v_total_docs, v_pending_fix
    FROM public.documentos_repartidor
    WHERE repartidor_id = NEW.repartidor_id
      AND tipo <> NEW.tipo;

    -- Sumar el documento actual que se está insertando/actualizando
    v_total_docs := v_total_docs + 1;

    IF v_total_docs >= 3 AND v_pending_fix = 0 THEN
      UPDATE public.profiles
      SET estado_verificacion = 'en_revision',
          is_available = false
      WHERE id = NEW.repartidor_id;
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_documentos_repartidor_sync ON public.documentos_repartidor;
CREATE TRIGGER trg_documentos_repartidor_sync
  BEFORE INSERT OR UPDATE ON public.documentos_repartidor
  FOR EACH ROW
  EXECUTE FUNCTION public.trg_sync_driver_docs_to_review();

-- 8. Trigger en public.profiles: bloquea que un repartidor no activo se conecte
--    o altere su propio estado_verificacion aunque intente saltarse la app.
CREATE OR REPLACE FUNCTION public.trg_enforce_driver_verification_guard()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller_role text;
BEGIN
  IF NEW.role = 'repartidor' THEN
    v_caller_role := public.get_my_role();

    -- Un repartidor nunca puede auto-aprobarse ni cambiar su estado_verificacion
    IF auth.uid() IS NOT NULL AND v_caller_role <> 'admin' THEN
      IF NEW.estado_verificacion IS DISTINCT FROM OLD.estado_verificacion
         OR NEW.motivo_verificacion IS DISTINCT FROM OLD.motivo_verificacion THEN
        RAISE EXCEPTION 'NO_AUTORIZADO_ESTADO_VERIFICACION';
      END IF;
    END IF;

    -- Ningún repartidor fuera de estado 'activo' puede ponerse en línea
    IF NEW.estado_verificacion <> 'activo' THEN
      IF NEW.is_available = true AND auth.uid() IS NOT NULL AND v_caller_role <> 'admin' THEN
        RAISE EXCEPTION 'REPARTIDOR_NO_ACTIVO';
      END IF;
      NEW.is_available := false;
    END IF;
  END IF;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_profiles_driver_verif_guard ON public.profiles;
CREATE TRIGGER trg_profiles_driver_verif_guard
  BEFORE UPDATE ON public.profiles
  FOR EACH ROW
  EXECUTE FUNCTION public.trg_enforce_driver_verification_guard();

-- 9. Reforzar list_available_orders y accept_order con estado_verificacion = 'activo'
CREATE OR REPLACE FUNCTION public.list_available_orders()
 RETURNS TABLE(
   id uuid,
   restaurant_name text,
   business_type text,
   delivery_zone_name text,
   payment_method text,
   driver_amount numeric,
   age_check_required boolean,
   created_at timestamp with time zone
 )
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM public.profiles p
     WHERE p.id = auth.uid()
       AND p.role = 'repartidor'
       AND COALESCE(p.is_active, true)
       AND p.estado_verificacion = 'activo'
       AND p.is_available
  ) THEN
    RETURN;
  END IF;

  RETURN QUERY
  SELECT o.id, o.restaurant_name, o.business_type::text, o.delivery_zone_name,
         o.payment_method, o.driver_amount, o.age_check_required, o.created_at
    FROM public.orders o
   WHERE o.status = 'ready' AND o.courier_id IS NULL
   ORDER BY o.created_at ASC
   LIMIT 50;
END;
$function$;

CREATE OR REPLACE FUNCTION public.accept_order(p_order_id uuid)
 RETURNS void
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO 'public', 'pg_temp'
AS $function$
DECLARE
  v_role text;
  v_verif text;
  v_rows int;
BEGIN
  SELECT role, estado_verificacion INTO v_role, v_verif
    FROM public.profiles
   WHERE id = auth.uid() AND COALESCE(is_active, true);

  IF v_role IS NULL THEN
    RAISE EXCEPTION 'Usuario no autenticado, sin perfil o cuenta desactivada';
  END IF;
  IF v_role <> 'repartidor' THEN
    RAISE EXCEPTION 'Solo los repartidores pueden aceptar pedidos (rol actual: %)', v_role;
  END IF;
  IF v_verif <> 'activo' THEN
    RAISE EXCEPTION 'REPARTIDOR_NO_ACTIVO';
  END IF;

  UPDATE public.orders
     SET courier_id = auth.uid(),
         status     = 'picked_up'
   WHERE id         = p_order_id
     AND status     = 'ready'
     AND courier_id IS NULL;

  GET DIAGNOSTICS v_rows = ROW_COUNT;
  IF v_rows = 0 THEN
    RAISE EXCEPTION 'El pedido ya fue tomado por otro repartidor o no está disponible';
  END IF;

  INSERT INTO public.audit_log (user_id, action, table_name, record_id, new_data)
  VALUES (auth.uid(), 'accept_order', 'orders', p_order_id::text,
          jsonb_build_object('courier_id', auth.uid(), 'new_status', 'picked_up'));
END;
$function$;

-- 10. RPCs de administración (todas validan get_my_role() = 'admin')

CREATE OR REPLACE FUNCTION public.admin_aprobar_documento(
  p_repartidor_id uuid,
  p_tipo text
) RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  IF public.get_my_role() <> 'admin' THEN
    RAISE EXCEPTION 'SOLO_ADMIN';
  END IF;

  UPDATE public.documentos_repartidor
  SET estado = 'aprobado',
      mensaje_admin = NULL,
      actualizado_en = now()
  WHERE repartidor_id = p_repartidor_id
    AND tipo = p_tipo;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'DOCUMENTO_NO_ENCONTRADO';
  END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_pedir_correccion_documento(
  p_repartidor_id uuid,
  p_tipo text,
  p_mensaje text
) RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_clean text := trim(COALESCE(p_mensaje, ''));
BEGIN
  IF public.get_my_role() <> 'admin' THEN
    RAISE EXCEPTION 'SOLO_ADMIN';
  END IF;
  IF length(v_clean) < 3 THEN
    RAISE EXCEPTION 'MENSAJE_CORRECCION_REQUERIDO';
  END IF;

  UPDATE public.documentos_repartidor
  SET estado = 'correccion',
      mensaje_admin = v_clean,
      actualizado_en = now()
  WHERE repartidor_id = p_repartidor_id
    AND tipo = p_tipo;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'DOCUMENTO_NO_ENCONTRADO';
  END IF;

  UPDATE public.profiles
  SET estado_verificacion = 'correccion',
      is_available = false
  WHERE id = p_repartidor_id
    AND role = 'repartidor';

  INSERT INTO public.mensajes_verificacion (
    repartidor_id, documento_tipo, autor, tipo, contenido, leido
  ) VALUES (
    p_repartidor_id, p_tipo, 'admin', 'texto_admin', v_clean, false
  );
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_activar_repartidor(
  p_repartidor_id uuid
) RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_aprobados int;
BEGIN
  IF public.get_my_role() <> 'admin' THEN
    RAISE EXCEPTION 'SOLO_ADMIN';
  END IF;

  SELECT count(DISTINCT tipo) INTO v_aprobados
  FROM public.documentos_repartidor
  WHERE repartidor_id = p_repartidor_id
    AND tipo IN ('cedula', 'licencia', 'matricula')
    AND estado = 'aprobado';

  IF v_aprobados < 3 THEN
    RAISE EXCEPTION 'DOCUMENTOS_INCOMPLETOS: Deben estar aprobados los 3 documentos (cédula, licencia y matrícula).';
  END IF;

  UPDATE public.profiles
  SET estado_verificacion = 'activo',
      is_active = true,
      motivo_verificacion = NULL
  WHERE id = p_repartidor_id
    AND role = 'repartidor';

  UPDATE public.mensajes_verificacion
  SET leido = true
  WHERE repartidor_id = p_repartidor_id AND leido = false;
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_rechazar_repartidor(
  p_repartidor_id uuid,
  p_motivo text
) RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_clean text := trim(COALESCE(p_motivo, ''));
BEGIN
  IF public.get_my_role() <> 'admin' THEN
    RAISE EXCEPTION 'SOLO_ADMIN';
  END IF;
  IF length(v_clean) < 3 THEN
    RAISE EXCEPTION 'MOTIVO_OBLIGATORIO';
  END IF;

  UPDATE public.profiles
  SET estado_verificacion = 'rechazado',
      is_active = false,
      is_available = false,
      motivo_verificacion = v_clean
  WHERE id = p_repartidor_id
    AND role = 'repartidor';
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_suspender_repartidor(
  p_repartidor_id uuid,
  p_motivo text
) RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_clean text := trim(COALESCE(p_motivo, ''));
BEGIN
  IF public.get_my_role() <> 'admin' THEN
    RAISE EXCEPTION 'SOLO_ADMIN';
  END IF;
  IF length(v_clean) < 3 THEN
    RAISE EXCEPTION 'MOTIVO_OBLIGATORIO';
  END IF;

  UPDATE public.profiles
  SET estado_verificacion = 'suspendido',
      is_active = false,
      is_available = false,
      motivo_verificacion = v_clean
  WHERE id = p_repartidor_id
    AND role = 'repartidor';
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_reactivar_repartidor(
  p_repartidor_id uuid
) RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  IF public.get_my_role() <> 'admin' THEN
    RAISE EXCEPTION 'SOLO_ADMIN';
  END IF;

  UPDATE public.profiles
  SET estado_verificacion = 'activo',
      is_active = true,
      motivo_verificacion = NULL
  WHERE id = p_repartidor_id
    AND role = 'repartidor'
    AND estado_verificacion = 'suspendido';

  IF NOT FOUND THEN
    RAISE EXCEPTION 'SOLO_DESDE_SUSPENDIDO';
  END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.driver_enviar_aviso_resubida(
  p_documento_tipo text DEFAULT NULL
) RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_estado text;
BEGIN
  SELECT estado_verificacion INTO v_estado
  FROM public.profiles
  WHERE id = auth.uid() AND role = 'repartidor';

  IF v_estado IS NULL THEN
    RAISE EXCEPTION 'SOLO_REPARTIDOR';
  END IF;
  IF v_estado NOT IN ('pendiente', 'en_revision', 'correccion') THEN
    RAISE EXCEPTION 'HILO_CERRADO';
  END IF;

  INSERT INTO public.mensajes_verificacion (
    repartidor_id, documento_tipo, autor, tipo, contenido, leido
  ) VALUES (
    auth.uid(), p_documento_tipo, 'repartidor', 'aviso_resubida', 'Ya lo subí, revise', false
  );
END;
$$;
