# Grisaia Translation

[English](README.md) · **Español**

*Grisaia: Shuuketsu no Hyakka* (グリザイア 集結の百果) es un juego de Android que solo está en japonés. Este proyecto lo traduce: una pequeña app descarga la traducción y la pone en el juego que tienes instalado en el móvil. Sin PC y sin root.

> **Es un proyecto no oficial, hecho por aficionados.** No lo hace, aprueba ni apoya CLYRE ni nadie más que haga el juego o tenga sus derechos. Por favor, no les pidas ayuda con esto.
>
> **Este repositorio no contiene archivos completos del juego.** Necesitas el juego original, instalado desde su tienda. Por favor, no compartas los archivos del juego ni los que esta app crea en tu móvil.

### [⬇ Descargar la app](https://github.com/Lyceriss/grisaia-hyakka-translation/releases/latest)

| Idioma | Estado |
|---|---|
| Español de España | Disponible |
| Inglés | Disponible |

## Qué está traducido

Los menús, las escenas de la historia, los personajes, las habilidades, los objetos, las misiones, los tutoriales y el texto dibujado en las imágenes: botones, títulos, sellos, carteles y onomatopeyas de los ataques. Se conservan los nombres de los personajes y los honoríficos (-san, -chan, senpai).

Algunas cosas siguen en japonés porque el servidor del juego las envía cada vez:

- los avisos y las noticias, la Ayuda y los textos legales;
- algunos nombres durante los combates, algunas etiquetas de la tienda y los mensajes automáticos del escuadrón;
- todo lo que escriben otros jugadores.

Los nombres de las técnicas definitivas también siguen en japonés, porque forman parte de los vídeos. La versión en inglés es nueva y puede que algún texto no quepa en su recuadro: si lo ves, [avísame](#problemas-o-errores).

## Qué necesitas

- Android 11 o posterior.
- Conexión wifi, tanto para la configuración como cada vez que pulses **Jugar** en la app.
- Unos 520 MB libres.
- El juego original instalado desde su tienda. **Ábrelo al menos una vez y deja que termine de descargar sus datos**; después, ciérralo.

## Instalación (solo la primera vez)

Se hace una sola vez y lleva unos minutos.

### 1. Instala la app

1. En el móvil, abre la [página de descarga](https://github.com/Lyceriss/grisaia-hyakka-translation/releases/latest) y descarga el archivo `.apk`.
2. Abre el archivo descargado. Android te pedirá permiso para instalar apps desde el navegador, y puede que Google Play Protect muestre un aviso. Es porque la app no viene de la tienda.
3. Abre **Grisaia Translation** y elige el idioma.

### 2. Activa el modo desarrollador

Si ya lo tienes activado, la app se salta este paso.

1. Pulsa **Configurar el permiso** y después **Abrir Ajustes**.
2. Toca 7 veces **Número de compilación**. En Xiaomi se llama **Versión del SO**; en Samsung está dentro de **Información de software**.
3. Vuelve a Grisaia Translation. Pasa sola al paso siguiente.

### 3. Empareja la app

Sirve para que la app pueda cambiar los archivos descargados del juego.

1. Pulsa **Abrir Ajustes**. La app te lleva a las opciones de desarrollador.
2. Activa **Depuración inalámbrica** y acepta si Android te pide confirmación.
3. Toca el **nombre** «Depuración inalámbrica», no el interruptor, para entrar.
4. Elige **emparejar o vincular con código**. No elijas la opción del código QR.
5. Aparece una ventana con un código de 6 cifras. **No la cierres.** Baja la barra de notificaciones, busca la de Grisaia Translation, pulsa **Escribir código** y escribe las 6 cifras.
6. Cuando diga que el permiso está listo, vuelve a la app.

Si el código es incorrecto o ha caducado, abre otra vez la ventana de emparejar y usa el código nuevo.

### 4. Pulsa Jugar

**La primera vez tarda un poco**: la app descarga unos 70 MB y después pone la traducción. El tiempo depende de tu conexión y de tu móvil. La app te muestra el progreso en todo momento:

1. **Descargando**, con los MB que lleva.
2. **Poniendo la traducción**, con los elementos que lleva.
3. El juego se abre solo cuando está todo listo.

No abras el juego por tu cuenta hasta que termine. Si se interrumpe, pulsa **Jugar** otra vez.

## A partir de ahí

Abre siempre el juego con **Jugar** en Grisaia Translation. Comprueba si hay cambios, descarga solo lo nuevo y abre el juego. Si no hay novedades, tarda unos segundos.

No hay que repetir la configuración, ni siquiera al reiniciar el móvil. Si te conectas a otra wifi, puede que Android pregunte por ella: marca **Permitir siempre** y pulsa **Permitir**.

## Actualizaciones

- **Traducción:** no hace falta volver a descargar la app. Los archivos de la traducción vienen de este repositorio, y la app coge los nuevos cuando pulsas **Jugar**.
- **Juego:** lo nuevo sale en japonés hasta que se traduce aquí. Después te llega de la misma forma.
- **App:** solo hace falta una versión nueva si una actualización cambia el funcionamiento interno del juego, o para corregir un fallo de la propia app. La app te avisa cuando la hay; instálala encima de la que tienes.

## ¿Problemas o errores?

[Abre un issue](https://github.com/Lyceriss/grisaia-hyakka-translation/issues) si algo falla o ves un error en la traducción. Se corregirá en la siguiente actualización. Incluye, por favor:

- Si es un error de traducción: una captura y en qué parte del juego sale.
- Si es un problema de la app: el modelo de móvil, la versión de Android y el texto que sale al pulsar **Detalles** en la app, que se copia solo. Los issues son públicos, así que revísalo antes de publicarlo.

No publiques los datos de tu cuenta del juego.

## Volver al japonés

Pulsa **Volver al japonés** en la app **antes de desinstalarla**. El juego descargará otra vez sus archivos originales (unos 230 MB). Tu cuenta y tu progreso no se tocan.

## Cómo funciona

El juego descarga sus textos e imágenes en el móvil. La traducción solo cambia esos archivos descargados:

1. La app lee de este repositorio la lista de cambios y la compara con los archivos de tu móvil.
2. Descarga **solo las diferencias** entre cada archivo original y su versión traducida.
3. Las aplica sobre **tu propia copia** de los archivos. Antes comprueba cada original: si no es el esperado, por ejemplo tras una actualización del juego, lo deja en japonés.
4. Actualiza la lista de archivos del juego, para que acepte los nuevos tamaños, y abre el juego.

Los archivos del juego están cifrados. La app encuentra las claves en el juego que tienes instalado; no están ni en la app ni en este repositorio.

Android no deja que una app cambie los archivos de otra. Por eso la configuración usa la **depuración inalámbrica**, una función de Android para desarrolladores: la app se conecta a tu propio móvil, sin root.

**Lo que no hace:**

- No modifica ni sustituye la app del juego, ni se salta su licencia de la tienda.
- No cambia las reglas, los combates, las compras ni tu progreso, y no da ninguna ventaja.
- No te pide tu cuenta del juego.

## Aspectos legales y seguridad

- **Riesgo para tu cuenta:** cambiar los archivos descargados del juego **puede ir contra sus normas**, que prevén sanciones de hasta la expulsión de la cuenta. Úsala bajo tu responsabilidad.
- **Qué hay en este repositorio:** el código de la app, los textos traducidos y las diferencias de cada archivo. Las diferencias incluyen las partes redibujadas de las imágenes traducidas y necesitan los archivos originales para funcionar.
- **Situación legal:** una traducción de aficionados se basa en una obra ajena, y las normas cambian según el país. Este proyecto es gratuito y sin ánimo de lucro. Si tienes derechos sobre el juego y algo te preocupa, [abre un issue](https://github.com/Lyceriss/grisaia-hyakka-translation/issues).
- **Privacidad:** la app solo se conecta a GitHub, para la traducción, y al servidor público de archivos del juego, para ver si hay cambios y descargar archivos originales. No lleva anuncios ni seguimiento y no recoge tus datos.
- **Depuración inalámbrica:** la app la enciende mientras trabaja y después la apaga.

## Licencia

El código escrito para este proyecto tiene [licencia MIT](LICENSE). Las bibliotecas que usa conservan las suyas: mira las [licencias de terceros](app/LICENCIAS.md).

La licencia MIT **no cubre el juego ni el contenido de la traducción**. *Grisaia: Shuuketsu no Hyakka*, su nombre, sus personajes, sus textos y sus imágenes son de sus titulares, y los textos e imágenes traducidos se basan en ellos.

[Código de la app](app/)
