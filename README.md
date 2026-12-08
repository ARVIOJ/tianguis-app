# tianguis-app — clóset digital (ropa, maquillaje, brochas, fragancias)

Closet digital: guardas tu ropa, maquillaje, brochas y fragancias, armas
looks con ellos, y cambias con otra gente lo que ya no te pones.

Monorepo de tres modulos (libreria de dominio + API REST + cliente), con
los SDKs reales de AWS (SES para el correo, S3 para las fotos) apuntando a
**floci** (https://floci.io) en local. Pasar a produccion es quitar el
`endpointOverride` y poner credenciales de verdad: el codigo no cambia.

## Estructura

```
myapp/
├── myapp-domain/     # libreria: Item, Look, WearLog, User, OtpCode + soft-delete
├── myapp-api/        # Spring Boot 3.4 + Java 21: OTP por SES, fotos por S3, JWT
├── myapp-client/      # Angular 19 standalone: clóset + looks
├── docker-compose.yml # postgres + floci + api + client
└── .github/workflows/ci-cd.yml
```

## El dominio

En vez de una tabla por categoria, `Item.attributes` guarda en JSONB lo que
varia segun el tipo. Una tabla por categoria obligaria a migrar el esquema
cada vez que aparezca un atributo nuevo; esto no:

- **ROPA**: talla, color, temporada
- **MAQUILLAJE**: tono, acabado, ml restante
- **BROCHA**: tipo de cerda, uso
- **FRAGANCIA**: notas, ml restante

Un **Look** combina items de cualquier categoria (ropa + maquillaje +
fragancia a la vez). Cada vez que te lo pones se guarda en `WearLog`, que
alimenta `/analytics/cost-per-wear` y `/analytics/unused-items`.

`Look.canvas` es la segunda columna JSONB del proyecto y guarda el
**tablero**: donde quedo pegado cada recorte sobre el tapete.

```json
{"pieces": [{"kind": "ITEM", "itemId": 3, "x": 42.5, "y": 61.0, "rot": -4, "scale": 1.2, "z": 5}]}
```

`x`/`y` son porcentajes del tapete medidos al centro de la pieza, no
pixeles: asi el look se ve igual en una laptop que en el telefono.
`PUT /looks/{id}/canvas` es el unico endpoint que toca la composicion --
el lienzo manda y el backend re-sincroniza `closet_look_item` con las
piezas que llegaron, filtrando las que no son del usuario. Por eso
arrastrar un recorte al tapete es lo mismo que agregarlo al look.

## El front

Tres materiales y nada mas: **noir** (el fondo, un cuarto oscuro de
estudio), **papel** (cada prenda es un recorte de revista con la orilla
rasgada) y **tapete** (el tapete de corte verde donde se arma el look).

| Pantalla        | Que es                                                          |
|-----------------|-----------------------------------------------------------------|
| `/login`        | Un panel de vidrio partido sobre penumbra: formulario a la izquierda, escenario a la derecha. OTP en seis casillas con pegado y autoavance. |
| `/items`        | El closet como lookbook: recortes colgados con angulos distintos y pie de foto de periodico. |
| `/looks`        | La mesa de trabajo: el cajon a la izquierda, el tapete a la derecha, barra flotante para girar / escalar / apilar. |
| `/analytics`    | Dos reportes, sin adornos.                                       |
| `/tianguis`     | La calle: papel picado, puestos con toldo de rayas y letreros de carton. Aqui sube el color, porque el closet es un cuarto en penumbra y el tianguis no. |

### La orilla rasgada

No es una imagen ni un `border`: es un filtro SVG
(`shared/paper-filters`) que se declara una vez en el shell y cualquier
`<img>` usa desde CSS con `filter: url(#vTorn1)`. El truco es engordar la
silueta con `feMorphology` para inventar el margen de papel, empujar esa
orilla con `feTurbulence` + `feDisplacementMap` para desgarrarla, y
encima meterle fibra de periodico en `multiply`. Hay tres variantes con
distinta `seed` para que dos recortes vecinos nunca se rasguen igual.

Como el filtro parte de la silueta, funciona igual con una foto sin fondo
(rasga el contorno de la prenda) que con una foto normal (rasga el
rectangulo, como una hoja arrancada de una revista).

### Los stickers del tapete

El cajon del tablero tiene dos gavetas: las prendas del closet y doce
**adornos** -- tijeras, carrete, seguro, boton, cinta metrica, gancho,
etiqueta, polaroid, tachuela, estrella, corazon y cempasuchil. Son objetos
de mesa de costura, no iconos de interfaz, y van en SVG (`shared/sticker`)
para que escalen sin pixelearse y no metan binarios al repo. El filtro
`#vSticker` les pone el borde blanco troquelado: una calcomania se corta
con maquina, un recorte se arranca a mano, y esa diferencia es la que
distingue los dos materiales cuando estan pegados en el mismo tapete.

Los adornos se repiten (hay un boton de duplicar en la barra flotante) y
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
y se leen como `ITEM`, asi que nada se rompe al actualizar.

## El tianguis

Lo que ya no te pones, a alguien le hace falta. Cada closet pone un
**puesto**, saca al mantel la ropa dormida, y los trueques salen de que a
dos personas les guste algo del otro.

```
tianguis_stall     -- el puesto: nombre, rumbo, ubicacion aproximada, abierto/cerrado
tianguis_listing   -- una prenda del closet sobre el mantel
tianguis_interest  -- "me late": un puesto levanto la mano por una prenda de otro
tianguis_trade     -- esta prenda por esta otra, con una confirmacion por lado
```

El flujo es el del tianguis de verdad: te paseas por el pasillo, le dices
"me late" a algo, y cuando a esa persona tambien le late algo tuyo aparece
el **match**. De ahi eligen una prenda de cada lado y los dos confirman.
Con las dos confirmaciones el trueque queda `HECHO` y las prendas salen
del tianguis (el cambio se hace en persona; la app solo los junta).

Tres decisiones que vale la pena tener claras:

1. **Publicar es voluntario.** La analitica de "sin usar" alimenta
   *sugerencias*, no publicaciones. Nada sale del closet a la vista de
   otros sin que alguien lo elija. La unica excepcion es
   `auto_publish_days`, que se prende a mano sabiendo lo que hace.
2. **El match se deduce, no se guarda.** Existe cuando hay dos "me late"
   cruzados entre los mismos dos puestos. Asi quitar el interes deshace el
   match solo y no hay dos verdades que puedan pelearse.
3. **La ubicacion no sale del servidor.** Se recorta a dos decimales
   (~1 km) en el navegador *y* otra vez en el backend, y la API solo
   devuelve distancias redondeadas -- nunca coordenadas. Los demas ven
   "a 3 km", jamas un punto en un mapa. Se pide solo cuando la persona
   aprieta el boton, y se puede olvidar sin cerrar el puesto.

Un VIEWER puede pasearse por el pasillo pero no publicar, ni levantar la
mano, ni cerrar trueques: eso mueve ropa que no es suya.

### La cita

Cerrar el trueque no es el final: falta quedar de verse. Los campos
`meet_*` viven en `tianguis_trade` porque una cita no tiene vida propia
sin un trueque cerrado detras.

Uno propone lugar, dia y hora; el otro confirma. Nadie confirma su propia
propuesta, y proponer algo distinto reinicia la confirmacion: si la otra
persona ya habia dicho que si a otro lugar, ese si deja de valer.

El **contacto** (`tianguis_stall.contact`: WhatsApp, Instagram, correo) se
escribe una vez y solo aparece en `TradeDTO.theirContact` cuando el
trueque esta `HECHO`. En el pasillo no viaja nunca.

Un detalle que costo encontrar: al cerrarse el trueque las dos prendas
salen del mantel, con lo que el interes cruzado deja de "verse" y el match
desaparecia de `/matches` -- justo cuando mas falta hace, porque ahi es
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
  `z-index` mayor para que las cuerdas se pierdan detras.
- El **papel picado** ya no es una foto estirada sino ocho banderines
  sueltos: `shared/papel-picado` los cuelga de una parabola (que es a lo
  que se parece una cuerda colgada en distancias cortas) y le da a cada
  uno la inclinacion de la curva en su punto, amortiguada porque el papel
  pesa. Asi la guirnalda se alarga, se repite y cambia de comba sin volver
  a tocar imagenes. El alto del contenedor lo calcula el componente
  (comba + tamano del banderin): fijarlo en el CSS hacia que los
  banderines se desbordaran sobre el titulo en cuanto se movia la comba.

**Credito**: los banderines salen de un paquete de Freepik. La licencia
gratuita exige el credito visible, y por eso `/tianguis` lleva la linea
"disenados por Freepik" al pie. Si el paquete se bajo con suscripcion
aplica la licencia premium y esa linea se puede quitar.

Van en `public/img/` y no en `public/tianguis/` a proposito: una carpeta
con el mismo nombre que una ruta de Angular hacia que nginx respondiera un
301 al directorio en vez de entregar la app.

### Quitar el fondo

Pasa **en el navegador**, antes de subir la foto: `BackgroundRemovalService`
corre RMBG-1.4 con transformers.js, intenta WebGPU y se cae a WASM. Lo que
llega a S3 ya es el PNG recortado a la silueta.

- El modelo (~45 MB) se descarga la primera vez y se queda en la Cache API
  del navegador; el peso de `@huggingface/transformers` viaja en un chunk
  aparte, no en el bundle inicial.
- Los `.wasm` de onnxruntime los sirve el CDN de jsDelivr por omision. Si
  el despliegue tiene que ser autocontenido, hay que copiarlos al `public/`
  y apuntar `env.backends.onnx.wasm.wasmPaths` ahi.
- Si falla lo que sea, se sube la foto original y ya. Quitar el fondo es
  una mejora, no un requisito para agregar una prenda.

## Por que floci y no AWS

`MailService` y `ObjectStorageService` usan el **SDK real de AWS**
(`software.amazon.awssdk:ses` / `:s3`), no un simulador ni JavaMailSender.
Lo unico que cambia en local es el `endpointOverride` que apunta a floci,
asi que el codigo que corre aqui es el mismo que correria contra AWS: las
URLs se firman igual, el CORS del bucket importa igual, y los errores que
salen son los de verdad.

## Correrlo local

```bash
docker compose up --build
```

- API: http://localhost:8080/api/v1/swagger-ui.html
- Cliente: http://localhost:4200
- floci (para inspeccionar S3/SES directo si quieres): http://localhost:4566

Flujo: entras a `/login` → pides OTP → floci "envia" el correo via SES (no
llega a un buzon real, pero el SDK sí lo procesa) → validas el codigo →
entras a `/items`, agregas ropa/maquillaje con foto (sube directo a S3 via
URL firmada) → armas un `look` en `/looks` → lo marcas como usado →
revisas `/analytics/cost-per-wear` en Swagger.

## Siguientes pasos sugeridos

1. Notificaciones de verdad para el tianguis: hoy los matches y las citas
   solo se ven con un contador dentro de la app.
2. Un modo de ver un look terminado como imagen, para poder compartirlo
   fuera de la app.
3. Pruebas automatizadas del backend: la logica de match y trueque se ha
   probado de punta a punta a mano, pero no esta en CI.
