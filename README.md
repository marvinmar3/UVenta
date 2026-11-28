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

Para cargar los datos y abrir el panel de administración con una cuenta que ya esté registrada en UVenta:

```bash
UVENTA_ADMINS=tu-correo-institucional@estudiantes.uv.mx ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

La variable `UVENTA_ADMINS` asigna el rol de administrador al correo indicado al arrancar. Si la cuenta todavía no existe, regístrala y verifica el correo antes de iniciar la app con esa variable. Configura también la conexión a PostgreSQL y las variables de correo/OAuth requeridas por el entorno.

Los datos demo se insertan en la base configurada; no uses ese perfil contra una base de producción. Si las cuentas demo ya existen, el cargador no duplica publicaciones y solo completa las imágenes faltantes.
