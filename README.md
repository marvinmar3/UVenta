# UVenta

Plataforma web para la compra, venta y donación de artículos entre estudiantes de la Facultad de Ingeniería.

## Datos para una demostración

El perfil `demo` carga 16 publicaciones de ejemplo y dos reportes abiertos si todavía no existen sus cuentas de demostración. Puede añadirlos aunque la base ya tenga publicaciones propias. Los vendedores de muestra están inactivos: sus cuentas no tienen acceso de inicio de sesión. El perfil no se activa en el uso normal.

### Imágenes de las publicaciones demo

Descarga una foto JPEG para cada publicación y guárdala en `src/main/resources/static/img/demo/` con estos nombres exactos:

| Publicación | Archivo |
| --- | --- |
| Circuitos eléctricos, Dorf | `circuito-dorf.jpg` |
| Kit de resistencias y protoboard | `kit-resistencias-protoboard.jpg` |
| Arduino UNO con cables y sensores | `arduino-uno-sensores.jpg` |
| Calculadora científica Casio fx-991 | `calculadora-casio-fx991.jpg` |
| Bata de laboratorio, talla M | `bata-laboratorio-m.jpg` |
| Pastel de zanahoria por rebanada | `pastel-zanahoria-rebanada.jpg` |
| Apuntes de Estructura de datos | `apuntes-estructura-datos.jpg` |
| Asesoría de programación en Python | `asesoria-python.jpg` |
| Fresas con crema | `fresas-con-crema.jpg` |
| Lámpara de escritorio LED | `lampara-escritorio-led.jpg` |
| Multímetro digital | `multimetro-digital.jpg` |
| Mochila para laptop de 15 pulgadas | `mochila-laptop-15.jpg` |
| Sistemas digitales, Tocci | `sistemas-digitales-tocci.jpg` |
| Tutorías de Cálculo integral | `tutorias-calculo-integral.jpg` |
| Teclado mecánico compacto | `teclado-mecanico-compacto.jpg` |
| Brownies caseros (caja de 6) | `brownies-caja-6.jpg` |

Usa archivos JPEG reales con extensión `.jpg` (no basta con renombrar un PNG); imágenes cuadradas de alrededor de 800 × 800 px funcionan bien. Al iniciar con el perfil `demo`, el cargador asocia las fotos disponibles y también completa las asociaciones de las publicaciones demo que ya estuvieran en la base. Si falta algún archivo, lo indica en el log y esa publicación conserva su imagen genérica hasta el siguiente inicio con el archivo presente.

Para cargar los datos demo, la aplicación asigna `ADMIN` al correo institucional configurado en `application.properties`. También puedes reemplazarlo al arrancar con `UVENTA_ADMINS`:

```bash
UVENTA_ADMINS=tu-correo-institucional@estudiantes.uv.mx ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Si la cuenta aún no existe, el primer inicio de sesión Microsoft crea el perfil y le asigna `ADMIN`. Configura la conexión a PostgreSQL y las credenciales de la aplicación Microsoft Entra ID (`AZURE_CLIENT_ID` y `AZURE_CLIENT_SECRET`) en el entorno.

### Inicio de sesión Microsoft

UVenta solo permite autenticarse con Microsoft. Se aceptan cuentas con dominio `@estudiantes.uv.mx`, `@egresados.uv.mx` y `@uv.mx`; el perfil se crea automáticamente con los datos proporcionados por Microsoft y se completa la información académica requerida en el primer acceso.

En macOS con zsh, define las credenciales de Entra ID en la terminal que iniciará la aplicación:

```zsh
export AZURE_CLIENT_ID="id-de-cliente"
read -s "AZURE_CLIENT_SECRET?Secreto de cliente de Entra ID: "; echo
export AZURE_CLIENT_SECRET
./mvnw spring-boot:run
```

No guardes el secreto en el repositorio. El flujo ya no usa Gmail/SMTP ni contraseñas locales o códigos de verificación.

### Publicaciones y apoyo a la FIEE

Cada cuenta `USUARIO` comienza con cinco publicaciones gratuitas. Al agotarlas, puede seguir usando la plataforma y editar sus publicaciones, pero para publicar de nuevo debe elegir una actividad en **Dar y Recibir**, realizarla y enviar evidencia para revisión. La aprobación renueva el cupo y agrega la insignia **Colaborador FIEE**. Las cuentas administradoras no tienen límite.

El cupo inicial se configura con `UVENTA_CUPO_BLOQUE_INICIAL` y los bloques otorgados por las actividades iniciales con `UVENTA_CUPO_BLOQUE_RENOVACION` (ambos son `5` por defecto). Para personalizar la renovación de un despliegue existente, configura el valor antes de ejecutar la migración V10.

Las imágenes de publicaciones, banners y evidencias aceptan JPG, PNG, WEBP, GIF, BMP y HEIC/HEIF. Las fotos HEIC/HEIF se convierten en el navegador; todas las imágenes se normalizan en el servidor a JPEG, con un límite de 5 MB y protección contra resoluciones excesivas.

Los datos demo se insertan en la base configurada; no uses ese perfil contra una base de producción. Si las cuentas demo ya existen, el cargador no duplica publicaciones y solo completa las imágenes faltantes.
