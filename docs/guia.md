# Fairy Expand 0.23.0

**Efectos → Clásicos** reúne las 80 escenas del controlador. La bombilla identifica las escenas que se reproducen sin móvil. Elige una tarjeta y espera la respuesta antes de cerrar la app. El botón **Recuperar escena nativa** reenvía la última escena que las tres tiras confirmaron. Si la versión con colores ajustados se ve extraña, prueba **Solo escena** para omitir la segunda escritura de la paleta.

**Efectos** reproduce al tocar una tarjeta o variante. El botón ▶ reproduce sin abrir los ajustes. Para conservar una animación compatible al alejarte, pulsa el icono de descarga, confirma y espera a que terminen los ocho pasos. Se sustituye el dibujo de las tres tiras.

**Más** es la quinta pestaña. Abre Ruleta, Audio, Espacio o Mapa. En Audio puedes elegir una, dos, tres o cinco vueltas por pista. La sesión multimedia ofrece portada, pausa, reinicio y siguiente. La superficie concreta de los controles depende del teléfono.

**Aurora en espiral** separa el avance de la luz y el giro del color. Prueba Seda · bajar y volver para ver el llenado, o bien Ondas sin apagar para mantener el fondo iluminado. En Editar puedes elegir Degradado. El dado ofrece mezclas opcionales.

**Segundo plano.** Puedes minimizar durante un efecto en vivo con el móvil cerca. El servicio Bluetooth se detiene al terminar el efecto, cerrar la tarea o perder definitivamente la conexión. No se mantiene un bloqueo permanente de CPU. Android puede reducir la actividad en suspensión. Para guardar una secuencia, permanece en la pantalla de envío hasta terminar.

**Luces → Horario diario** permite consultar y programar encendido y apagado en las tres tiras. Las horas iniciales son 17:00 y 00:00. El botón Leer consulta cuántas coinciden con esas horas. Programar sincroniza el reloj y solicita repetición diaria. No se activa al instalar. El controlador debe permanecer alimentado y admitir temporizadores compatibles. Programar usa las posiciones 2 y 3 del primer banco y sustituye sus horas inactivas. Si detecta horarios activos ajenos en ese banco, se detiene. El segundo banco no se consulta. Comprueba el resultado tras el envío y vuelve a leer después de un corte de corriente. La ejecución a la hora prevista queda pendiente de validación física.

El teléfono calcula ocho imágenes de todo el recorrido, omite los puentes configurados y envía a cada controlador solo su tramo orientado. Cada tira repite su parte por separado. El movimiento avanza a saltos, los pulsos se aproximan variando la cantidad de LED encendidos y puede haber desfase. Para tener todos los pasos y un reloj común, mantén la reproducción en directo. [Pruebas y límites](autonomia.md).

**Efectos → Banderas** permite elegir entre 13 paletas, dejar franjas fijas o guardar el movimiento. Para corregir un desfase estable, usa **Luces → Ajustes avanzados → Desfase sin móvil** y pulsa **Reenviar con ajustes**.

**Conexión.** Las escenas con paleta empiezan con el brillo seleccionado. Si se interrumpe una conexión al enviar una escena, se intenta una vez más. Si falta una respuesta de posición, revisa el orden en Luces.

**Luces → Ajustes avanzados → Verificar 80 escenas** desconecta Bluetooth entre escenas. La app lee el estado antes de soltar las conexiones. No necesita usar la cámara. La prueba puede producir destellos, limita el brillo al 37 % y termina al salir de la aplicación.

**Efectos** incluye diez ondas con fondo iluminado. La espiral inicial baja desde la punta y vuelve. Estas animaciones de 600 LED necesitan la app abierta porque las calcula el teléfono.

**Audio** ofrece diez villancicos en dos timbres, con un tempo más alegre en Serie clásica. También puedes repetir el audio de un archivo local desde el selector de Android.

En Escenas → Efectos, abre Espirales. La primera baja desde la punta y después regresa. Auroras y Seda viva mantienen el fondo encendido. Para cambiar el ritmo o la distribución de colores, entra en Editar.

**Espacio** recorre las caras del pino según el mapa de LED. Sin mediciones usa la hélice estimada. Para identificar un lado, pulsa Ruleta y Mostrar el frente. El participante 1 se coloca ahí y los demás se reparten por igual hacia la derecha mirando al árbol. Detener libera el control del juego y permite cambiar la cantidad de personas o el sonido. El resultado selecciona un sector al azar, sin detectar personas. Los pitidos se programan cuando el teléfono termina de enviar cada cambio de sector. Las tiras pueden presentar retraso.

## Calibrar

1. Antes de medir, ajusta el orden, los tramos verticales, las inversiones y el sentido del montaje en Luces y Dibujo. Si cambias de montaje, revisa el mapa antes de reutilizarlo.
2. En Mapa, abre la cámara y apoya el teléfono en vertical. Alinea la punta y la base con el triángulo. Evita espejos y otras luces. Se alternan patrones luminosos. Evita el escaneo si alguien es sensible a los destellos.
3. Selecciona Frente y lee sin mover el teléfono durante los 24 patrones. Para cubrir otras caras muévete un cuarto de vuelta alrededor del árbol y selecciona el lado correspondiente. La derecha se define mirando desde el frente. La cámara solo se necesita para esta lectura.
4. Comprueba el frente y corrige LED individuales si es necesario. Solo se guardan estimaciones de ángulo y altura en el teléfono. La perspectiva y los reflejos pueden producir errores. Las luces ocultas conservan su posición teórica. El mapa se utiliza para el pino 3D y los efectos espaciales. Los efectos lineales siguen el orden del cable.

## Audio

Audio reproduce villancicos en el teléfono, incluso al salir de la app. Elige Serie clásica o Caja musical y una canción, o inicia el orden aleatorio. Detén el sonido desde Audio o la notificación. Los efectos Bluetooth por LED requieren mantener la aplicación abierta. Música, en cambio, activa los micrófonos de las tiras y sustituye la escena. El teléfono no necesita permiso de micrófono.

## Usar el mismo árbol desde otro teléfono

1. En el teléfono de origen, detén el efecto y abre **Luces → Compartir montaje → Exportar**. Elige Descargas y guarda Mi-arbol.json.
2. Comparte el archivo en privado. Contiene las tres direcciones Bluetooth en texto legible, los nombres, el orden, las inversiones, tramos, mapa, grupos, ajustes de color, brillo, favoritos, dibujo actual si existe y copias de efectos. No incluye imágenes de la cámara. No lo subas a un repositorio ni lo adjuntes a reportes de errores.
3. Cierra la app de origen. En el otro teléfono instala la edición pública de la versión 0.16 o posterior y permite el acceso a dispositivos cercanos. En **Luces → Importar** selecciona el archivo, revisa el resumen y pulsa **Aplicar**. Si ya había otro montaje, expórtalo antes. La aplicación se reinicia.
4. Pulsa Buscar si hace falta y comprueba el frente. Solo un teléfono a la vez debe controlar las tiras. Una copia es una foto de los ajustes en el momento de exportar. Vuelve a compartirla si cambias el montaje o la calibración.
