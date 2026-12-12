# Assets — Jagoo Socios

Coloca aquí todos los archivos de imagen y fuentes. Abajo está la lista completa de lo que el sitio espera encontrar.

## Logos
| Archivo                  | Uso                                      | Tamaño recomendado |
|--------------------------|------------------------------------------|--------------------|
| `logo-jagoo-black.svg`   | Header (fondo blanco)                   | 110 × auto px      |
| `logo-jagoo-white.svg`   | Footer (fondo negro)                    | 110 × auto px      |
| `favicon.ico`            | Pestaña del navegador                   | 32 × 32 px         |
| `og-image.jpg`           | Open Graph / preview en redes sociales  | 1200 × 630 px      |

## Hero
| Archivo        | Uso                                            | Tamaño recomendado |
|----------------|------------------------------------------------|--------------------|
| `hero-bg.jpg`  | Fondo hero — foto de Loja/Oriente, alta res   | 1920 × 1080 px min |

Aplícala en `styles.css` descomentando:
```css
/* .hero { background-image: url('assets/hero-bg.jpg'); ... } */
```

## Artículos
| Archivo          | Sección      | Contenido sugerido           |
|------------------|--------------|------------------------------|
| `article-1.jpg`  | Tarjeta 1    | Documento / papelería        |
| `article-2.jpg`  | Tarjeta 2    | Local de negocio en el Oriente |
| `article-3.jpg`  | Tarjeta 3    | Pantalla del portal          |
| `article-4.jpg`  | Tarjeta 4    | Vista de la app Jagoo        |

## Testimonios (avatares)
| Archivo               | Negocio                 |
|-----------------------|-------------------------|
| `testimonial-1.jpg`   | La Orquídea · Loja      |
| `testimonial-2.jpg`   | Sabor del Cóndor · Zamora |

## Repartidores
| Archivo         | Uso                                          |
|-----------------|----------------------------------------------|
| `courier-1.jpg` | Foto principal — repartidor Jagoo en moto   |
| `courier-2.jpg` | Foto secundaria — repartidor en bici/caminando |

## Logos de marcas aliadas
Coloca logos propios de negocios ficticios de Loja y el Oriente:

| Archivo                    | Negocio ficticio         |
|----------------------------|--------------------------|
| `brand-orquidea.png`       | La Orquídea              |
| `brand-condor.png`         | Sabor del Cóndor         |
| `brand-rincon-lojano.png`  | El Rincón Lojano         |
| `brand-amazonas.png`       | Amazonas Grill           |
| `brand-heladeria.png`      | Heladería Zamora         |
| `brand-panaderia.png`      | Panadería El Dorado      |
| `brand-sushi.png`          | Sushi Oriente            |
| `brand-pizza.png`          | Pizza Loja Center        |

Una vez que tengas los archivos, reemplaza los `<div class="brands__logo"><span class="logo-pill">…</span></div>`
en `index.html` por:
```html
<div class="brands__logo">
  <img src="assets/brand-orquidea.png" alt="La Orquídea" />
</div>
```

## Video
Para la sección "¡Únete a Jagoo!" reemplaza el `<div class="video-placeholder">` en `index.html` por:
```html
<iframe
  src="https://www.youtube.com/embed/TU_ID_VIDEO"
  title="¡Únete a Jagoo!"
  allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
  allowfullscreen>
</iframe>
```
