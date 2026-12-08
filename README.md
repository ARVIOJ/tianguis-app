<div align="center">

# Vestidor.

### Your closet, on paper.

A digital closet for clothes, makeup, brushes and fragrances: catalogue what you
own, build looks as paper collages on a cutting mat, and swap what you no longer
wear at a Mexican street-market *tianguis*.

![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot 3.4](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Angular 19](https://img.shields.io/badge/Angular-19-DD0031?style=flat-square&logo=angular&logoColor=white)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![AWS SDK](https://img.shields.io/badge/AWS%20SDK-S3%20%7C%20SES-FF9900?style=flat-square&logo=amazonwebservices&logoColor=white)
![Docker Compose](https://img.shields.io/badge/Docker%20Compose-ready-2496ED?style=flat-square&logo=docker&logoColor=white)

</div>

![Building a look on the cutting mat: garment cutouts with torn-paper edges, sewing stickers and a marching-ants selection frame](docs/screenshots/looks.webp)

| <img src="docs/screenshots/login.webp" alt="Sign-in screen: split glass panel over a dark studio" width="100%"> | <img src="docs/screenshots/closet.webp" alt="The closet screen: garments hung as magazine cutouts with newspaper captions" width="100%"> |
|:---|:---|
| **Sign in** — a split glass panel over a dark studio. One-time code in six boxes, with paste and auto-advance. | **The closet** — every piece hangs as a magazine cutout, at its own angle, with a newspaper caption. |

## Features

- **Everything you own, in four categories.** Clothes, makeup, brushes and
  fragrances, each with its own attributes in a JSONB column instead of a table
  per category — a new attribute never means a schema migration.
- **Looks on a cutting mat.** Drag cutouts and twelve sewing-table stickers onto
  the mat, then rotate, scale and stack them freely. The board is stored as JSON,
  in percentages, so a look looks the same on a laptop and on a phone.
- **Torn paper, computed live.** The ragged edge is an SVG filter chain
  (`feMorphology` → `feTurbulence` → `feDisplacementMap`), not a pre-cut image,
  so it follows the silhouette of whatever photo you upload.
- **Background removal in the browser.** RMBG-1.4 through transformers.js, WebGPU
  with a WASM fallback. What reaches S3 is already a cutout, and if the model
  fails the original photo is uploaded instead.
- **Swaps at the tianguis.** Put what you no longer wear on a stall; two crossed
  "me late" make a match, both sides confirm the trade, and then they agree on a
  place and a time. Contact details appear only once the trade is done.
- **Location that stays yours.** Coordinates are rounded to ~1 km in the browser
  *and* again on the server, and the API returns distances only — never a point
  on a map.

## Architecture

| Module | Stack | What lives there |
|---|---|---|
| `myapp-domain` | Java 21, JPA/Hibernate | Entities and repositories shared by everything else: `Item`, `Look`, `WearLog`, `User`, the tianguis tables, soft-delete. |
| `myapp-api` | Spring Boot 3.4, Liquibase | REST API, JWT + one-time-code sign-in, multi-tenancy by `X-Closet-Id`, analytics, tianguis rules. |
| `myapp-client` | Angular 19 (standalone, signals) | The three materials — noir, paper, cutting mat — plus the collage board and the tianguis street. |
| `floci` | **AWS SDK for Java** (`software.amazon.awssdk:s3`, `:ses`) | S3 and SES locally. The code uses the real SDK; only `endpointOverride` differs, so what runs here is what would run against AWS. |

## Run it locally

```bash
docker compose up --build
```

| | |
|---|---|
| Client | <http://localhost:4200> |
| API (Swagger) | <http://localhost:8080/api/v1/swagger-ui.html> |
| floci (S3/SES) | <http://localhost:4566> |

Sign-in needs a one-time code: floci "sends" it through SES, so it never reaches
a real inbox — read it from the API logs (`docker compose logs -f api`).

The tianguis rules are covered by JUnit 5 + Mockito, with no database or
container needed:

```bash
mvn -B verify
```

> `JWT_SECRET` has no default outside the `local` profile, and the API
> refuses to start without one of at least 32 bytes. `docker-compose.yml`
> sets a development value; to run the API on its own, either export
> `JWT_SECRET` or start it with `SPRING_PROFILES_ACTIVE=local`.

---

# Vestidor: cómo está hecho

Clóset digital: guardas tu ropa, maquillaje, brochas y fragancias, armas
looks con ellos, y cambias con otra gente lo que ya no te pones.

Monorepo de tres módulos (librería de dominio + API REST + cliente), con
los SDKs reales de AWS (SES para el correo, S3 para las fotos) apuntando a
**floci** (https://floci.io) en local. Pasar a producción es quitar el
`endpointOverride` y poner credenciales de verdad: el código no cambia.

## Estructura

```
myapp/
├── myapp-domain/     # librería: Item, Look, WearLog, User, OtpCode + soft-delete
├── myapp-api/        # Spring Boot 3.4 + Java 21: OTP por SES, fotos por S3, JWT
├── myapp-client/      # Angular 19 standalone: clóset + looks
├── docker-compose.yml # postgres + floci + api + client
└── .github/workflows/ci-cd.yml
```

## El dominio

En vez de una tabla por categoría, `Item.attributes` guarda en JSONB lo que
varía según el tipo. Una tabla por categoría obligaría a migrar el esquema
cada vez que aparezca un atributo nuevo; esto no:

- **ROPA**: talla, color, temporada
- **MAQUILLAJE**: tono, acabado, ml restante
- **BROCHA**: tipo de cerda, uso
- **FRAGANCIA**: notas, ml restante

Un **Look** combina items de cualquier categoría (ropa + maquillaje +
fragancia a la vez). Cada vez que te lo pones se guarda en `WearLog`, que
alimenta `/analytics/cost-per-wear` y `/analytics/unused-items`.

`Look.canvas` es la segunda columna JSONB del proyecto y guarda el
**tablero**: dónde quedó pegado cada recorte sobre el tapete.

```json
{"pieces": [{"kind": "ITEM", "itemId": 3, "x": 42.5, "y": 61.0, "rot": -4, "scale": 1.2, "z": 5}]}
```

`x`/`y` son porcentajes del tapete medidos al centro de la pieza, no
píxeles: así el look se ve igual en una laptop que en el teléfono.
`PUT /looks/{id}/canvas` es el único endpoint que toca la composición --
el lienzo manda y el backend re-sincroniza `closet_look_item` con las
piezas que llegaron, filtrando las que no son del usuario. Por eso
arrastrar un recorte al tapete es lo mismo que agregarlo al look.

## El front

Tres materiales y nada más: **noir** (el fondo, un cuarto oscuro de
estudio), **papel** (cada prenda es un recorte de revista con la orilla
rasgada) y **tapete** (el tapete de corte verde donde se arma el look).

| Pantalla        | Qué es                                                          |
|-----------------|-----------------------------------------------------------------|
| `/login`        | Un panel de vidrio partido sobre penumbra: formulario a la izquierda, escenario a la derecha. OTP en seis casillas con pegado y autoavance. |
| `/items`        | El clóset como lookbook: recortes colgados con ángulos distintos y pie de foto de periódico. |
| `/looks`        | La mesa de trabajo: el cajón a la izquierda, el tapete a la derecha, barra flotante para girar / escalar / apilar. |
| `/analytics`    | Dos reportes, sin adornos.                                       |
| `/tianguis`     | La calle: papel picado, puestos con toldo de rayas y letreros de cartón. Aquí sube el color, porque el clóset es un cuarto en penumbra y el tianguis no. |

### La orilla rasgada

No es una imagen ni un `border`: es un filtro SVG
(`shared/paper-filters`) que se declara una vez en el shell y cualquier
`<img>` usa desde CSS con `filter: url(#vTorn1)`. El truco es engordar la
silueta con `feMorphology` para inventar el margen de papel, empujar esa
orilla con `feTurbulence` + `feDisplacementMap` para desgarrarla, y
encima meterle fibra de periódico en `multiply`. Hay tres variantes con
distinta `seed` para que dos recortes vecinos nunca se rasguen igual.

Como el filtro parte de la silueta, funciona igual con una foto sin fondo
(rasga el contorno de la prenda) que con una foto normal (rasga el
rectángulo, como una hoja arrancada de una revista).

### Los stickers del tapete

El cajón del tablero tiene dos gavetas: las prendas del clóset y doce
**adornos** -- tijeras, carrete, seguro, botón, cinta métrica, gancho,
etiqueta, polaroid, tachuela, estrella, corazón y cempasúchil. Son objetos
de mesa de costura, no iconos de interfaz, y van en SVG (`shared/sticker`)
para que escalen sin pixelearse y no metan binarios al repo. El filtro
`#vSticker` les pone el borde blanco troquelado: una calcomanía se corta
con máquina, un recorte se arranca a mano, y esa diferencia es la que
distingue los dos materiales cuando están pegados en el mismo tapete.

Los adornos se repiten (hay un botón de duplicar en la barra flotante) y
no pertenecen a nadie: no cuentan como prendas del look.

Al seleccionar una pieza aparece el marco de **hormigas marchando** con
manijas en las esquinas y la etiqueta con su nombre debajo, girado junto
con la pieza. El punteado se dibuja con cuatro degradados y no con
`border: dashed` porque el borde punteado de CSS no puede animar su
desfase, y sin ese desfase no hay hormigas.

`Look.canvas` guarda los dos tipos con un discriminador:

```json
{"pieces": [
  {"kind": "ITEM",    "itemId": 3,          "x": 42.5, "y": 61, "rot": -4, "scale": 1.2, "z": 5},
  {"kind": "STICKER", "sticker": "TIJERAS", "x": 20,   "y": 22, "rot": -14, "scale": 1.1, "z": 6}
]}
```

Los lienzos guardados antes de que existieran los stickers no traen `kind`
y se leen como `ITEM`, así que nada se rompe al actualizar.

## El tianguis

Lo que ya no te pones, a alguien le hace falta. Cada clóset pone un
**puesto**, saca al mantel la ropa dormida, y los trueques salen de que a
dos personas les guste algo del otro.

```
tianguis_stall     -- el puesto: nombre, rumbo, ubicación aproximada, abierto/cerrado
tianguis_listing   -- una prenda del clóset sobre el mantel
tianguis_interest  -- "me late": un puesto levantó la mano por una prenda de otro
tianguis_trade     -- esta prenda por esta otra, con una confirmación por lado
```

El flujo es el del tianguis de verdad: te paseas por el pasillo, le dices
"me late" a algo, y cuando a esa persona también le late algo tuyo aparece
el **match**. De ahí eligen una prenda de cada lado y los dos confirman.
Con las dos confirmaciones el trueque queda `HECHO` y las prendas salen
del tianguis (el cambio se hace en persona; la app solo los junta).

Tres decisiones que vale la pena tener claras:

1. **Publicar es voluntario.** La analítica de "sin usar" alimenta
   *sugerencias*, no publicaciones. Nada sale del clóset a la vista de
   otros sin que alguien lo elija. La única excepción es
   `auto_publish_days`, que se prende a mano sabiendo lo que hace.
2. **El match se deduce, no se guarda.** Existe cuando hay dos "me late"
   cruzados entre los mismos dos puestos. Así quitar el interés deshace el
   match solo y no hay dos verdades que puedan pelearse.
3. **La ubicación no sale del servidor.** Se recorta a dos decimales
   (~1 km) en el navegador *y* otra vez en el backend, y la API solo
   devuelve distancias redondeadas -- nunca coordenadas. Los demás ven
   "a 3 km", jamás un punto en un mapa. Se pide solo cuando la persona
   aprieta el botón, y se puede olvidar sin cerrar el puesto.

Un VIEWER puede pasearse por el pasillo pero no publicar, ni levantar la
mano, ni cerrar trueques: eso mueve ropa que no es suya.

### La cita

Cerrar el trueque no es el final: falta quedar de verse. Los campos
`meet_*` viven en `tianguis_trade` porque una cita no tiene vida propia
sin un trueque cerrado detrás.

Uno propone lugar, día y hora; el otro confirma. Nadie confirma su propia
propuesta, y proponer algo distinto reinicia la confirmación: si la otra
persona ya había dicho que sí a otro lugar, ese sí deja de valer.

El **contacto** (`tianguis_stall.contact`: WhatsApp, Instagram, correo) se
escribe una vez y solo aparece en `TradeDTO.theirContact` cuando el
trueque está `HECHO`. En el pasillo no viaja nunca.

Un detalle que costó encontrar: al cerrarse el trueque las dos prendas
salen del mantel, con lo que el interés cruzado deja de "verse" y el match
desaparecía de `/matches` -- justo cuando más falta hace, porque ahí es
donde se quedan de ver. Por eso `matches()` vuelve a meter a la lista los
puestos con un trueque vivo, aunque ya no tengan nada publicado.

### Los assets

`public/img/tianguis/` trae diez piezas en WebP con alfa (348 KB en total):
la lona de los puestos, el letrero de madera donde va el nombre, y los ocho
banderines sueltos del papel picado.

- La lona es **una sola imagen** para las cuatro variantes de color: el
  granate se recorre con `hue-rotate` y las rayas blancas no se mueven,
  porque el blanco no tiene tono que rotar.
- El letrero cuelga del toldo con un margen negativo, y la lona va con
  `z-index` mayor para que las cuerdas se pierdan detrás.
- El **papel picado** ya no es una foto estirada sino ocho banderines
  sueltos: `shared/papel-picado` los cuelga de una parábola (que es a lo
  que se parece una cuerda colgada en distancias cortas) y le da a cada
  uno la inclinación de la curva en su punto, amortiguada porque el papel
  pesa. Así la guirnalda se alarga, se repite y cambia de comba sin volver
  a tocar imágenes. El alto del contenedor lo calcula el componente
  (comba + tamaño del banderín): fijarlo en el CSS hacía que los
  banderines se desbordaran sobre el título en cuanto se movía la comba.

**Crédito**: los banderines salen de un paquete de Freepik. La licencia
gratuita exige el crédito visible, y por eso `/tianguis` lleva la línea
"diseñados por Freepik" al pie. Si el paquete se bajó con suscripción
aplica la licencia premium y esa línea se puede quitar.

Van en `public/img/` y no en `public/tianguis/` a propósito: una carpeta
con el mismo nombre que una ruta de Angular hacía que nginx respondiera un
301 al directorio en vez de entregar la app.

### Quitar el fondo

Pasa **en el navegador**, antes de subir la foto: `BackgroundRemovalService`
corre RMBG-1.4 con transformers.js, intenta WebGPU y se cae a WASM. Lo que
llega a S3 ya es el PNG recortado a la silueta.

- El modelo (~45 MB) se descarga la primera vez y se queda en la Cache API
  del navegador; el peso de `@huggingface/transformers` viaja en un chunk
  aparte, no en el bundle inicial.
- Los `.wasm` de onnxruntime los sirve el CDN de jsDelivr por omisión. Si
  el despliegue tiene que ser autocontenido, hay que copiarlos al `public/`
  y apuntar `env.backends.onnx.wasm.wasmPaths` ahí.
- Si falla lo que sea, se sube la foto original y ya. Quitar el fondo es
  una mejora, no un requisito para agregar una prenda.

## Por qué floci y no AWS

`MailService` y `ObjectStorageService` usan el **SDK real de AWS**
(`software.amazon.awssdk:ses` / `:s3`), no un simulador ni JavaMailSender.
Lo único que cambia en local es el `endpointOverride` que apunta a floci,
así que el código que corre aquí es el mismo que correría contra AWS: las
URLs se firman igual, el CORS del bucket importa igual, y los errores que
salen son los de verdad.

## Correrlo local

```bash
docker compose up --build
```

- API: http://localhost:8080/api/v1/swagger-ui.html
- Cliente: http://localhost:4200
- floci (para inspeccionar S3/SES directo si quieres): http://localhost:4566

Flujo: entras a `/login` → pides OTP → floci "envía" el correo vía SES (no
llega a un buzón real, pero el SDK sí lo procesa) → validas el código →
entras a `/items`, agregas ropa/maquillaje con foto (sube directo a S3 vía
URL firmada) → armas un `look` en `/looks` → lo marcas como usado →
revisas `/analytics/cost-per-wear` en Swagger.

## Siguientes pasos sugeridos

1. Notificaciones de verdad para el tianguis: hoy los matches y las citas
   solo se ven con un contador dentro de la app.
2. Un modo de ver un look terminado como imagen, para poder compartirlo
   fuera de la app.
3. Pruebas del front: las reglas del tianguis ya están en JUnit y corren
   con `mvn -B verify`, pero el tablero de looks y el recorte de fondo
   siguen probados a mano.
