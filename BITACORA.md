# Bitácora de Trabajo
**Dominio elegido:** Tienda de Equipos de Redes

---

## Semana 1

### Avance del proyecto
Ya tenía instalada una máquina virtual con Linux. Esperaré a saber cuáles son los dominios para elegir ya que llegué tarde a esa clase.

### Antes de la clase, responde con tus palabras:
* **Cuál es tu dominio:** Tienda de Equipos de Redes
* **Por qué tu servidor no puede tocar el disco directamente:** Necesita llamar al SO mediante Syscalls.
* **Un ejemplo tuyo de cada capa:**
  1. *Programa de usuario* (Java).
  2. *Servicio que le pidió al SO* (El SO hace un llamado con Syscall al programa donde se consulta un espacio libre y devuelve el resultado).
  3. *Hardware que termina moviéndose* (Disco duro, CPU, lectores NFC).

### ANTES DE LA CLASE: Análisis de Procesos (`ps`)
| PID | PPID | STAT | Qué creo que es y por qué está en ese estado |
|---|---|---|---|
| 80862 | 80851 | Ss | Es la shell de comandos Zsh (`/usr/bin/zsh`). Está en estado **S** (Sleeping) a la espera de un nuevo comando, y tiene el modificador **s** por ser el líder de la sesión interactiva de la terminal. |
| 98575 | 80862 | R+ | Es el comando `ps` ejecutado para listar procesos. Está en estado **R** (Running) porque es la tarea que se está procesando activamente en la CPU en este preciso instante, y **+** por ejecutarse en primer plano (*foreground*). |
| 98576 | 80862 | S+ | Es el comando `head` que limita las líneas de la salida. Se encuentra en estado **S** (Sleeping) esperando datos por la tubería (*pipe*) del comando `ps`, y **+** por estar en primer plano. |

### Preguntas sobre la raíz del árbol
1. **El proceso con PID 1, ¿quién es y qué PPID tiene?**
   El proceso con PID 1 es `/sbin/init` (o `systemd`). Su columna **PPID** muestra el valor **0**. El número **0** representa al proceso kernel especial (a menudo llamado `swapper` o proceso del sistema), lo que significa que el proceso 1 no fue creado por otro proceso convencional de espacio de usuario.
2. **Por qué ese proceso es el único que no pudo ser creado por otro proceso:**
   Durante el arranque del equipo, el kernel de Linux toma el control del hardware y se inicializa en memoria. Al terminar, el kernel monta el sistema de archivos raíz y ejecuta directamente el binario `/sbin/init` (PID 1). Como no existía ningún otro proceso previo en el espacio de usuario ejecutando una llamada `fork()`, el propio kernel lo engendra de forma directa como el origen de todo el árbol de procesos.

### Comportamiento del Servidor en el SO
* **PID, PPID y proceso padre:**
  * PID del servidor: `109395`.
  * PPID: `80862`.
  * Proceso padre: La shell interactiva de comandos Zsh (`/usr/bin/zsh`) de la primera terminal (`pts/0`), la cual actuó como proceso padre al invocar y ejecutar el comando `java ServidorPedidos`.
* **Estado del servidor (STAT):**
  * Estado encontrado: `S` / `Sl` (Interruptible Sleep / Multi-threaded).
  * Por qué ese estado: El servidor pasa casi todo el tiempo bloqueado dentro de la instrucción `Thread.sleep(5000)`. En este estado de reposo, no requiere tiempo activo de CPU y permanece dormido a la espera de un evento del temporizador o de recibir pedidos/señales de E/S.
* **Porcentaje de CPU (%CPU):**
  * Consumo observado: `0.0%`.
  * Por qué es el número correcto: Es el valor esperado porque el proceso no está realizando cómputo ni operaciones matemáticas intensivas en el procesador. El planificador (*scheduler*) lo remueve de la cola de ejecución activa mientras espera en el `sleep()`.

---

## Semana 2

### AVANCE DEL PROYECTO
* **Qué es un proceso:** Un proceso es un software o programa que se está ejecutando en el sistema operativo.
* **Cómo vive tu servidor en el SO:**
  1. **PID (Process ID):** Número único que el sistema le asigna al servidor mientras corre.
  2. **PPID (Padre):** Es el PID del proceso que lanzó al servidor (la terminal/shell donde se ejecutó Java).
  3. **Estado (STAT):**
     * `S` (Sleeping): Su estado normal, esperando peticiones sin gastar CPU.
     * `R` (Running): Cuando está procesando activamente un pedido en la CPU.
     * `T` (Stopped): Cuando se pausa con `Ctrl + Z`. La `l` al lado (como `Sl`) indica uso de múltiples hilos (*threads*).
  4. **Consumo:**
     * CPU: Casi 0% la mayor parte del tiempo por el estado de reposo.
     * Memoria: Ocupa un bloque fijo de RAM (unos 30-80 MB) por la máquina virtual de Java (JVM).

### ANTES DE LA CLASE: Cambio de Contexto y Contenedores
* **Qué es el cambio de contexto:** Es el proceso que realiza el sistema operativo cada milisegundos al detener un proceso para darle la CPU a otro, guardando el estado actual para poder reanudarlo después sin pérdida de información.

#### Servidor dentro de un contenedor
| Componente | Tipo de control | ¿Qué hace? | Impacto en el servidor dentro del contenedor |
|---|---|---|---|
| **Namespace de PID** | Aislamiento visual de procesos | Oculta la lista global de procesos de la máquina real. | El servidor corre creyendo que es el proceso principal del sistema (**PID 1**). No puede ver ni interferir con otros procesos del host. |
| **Namespace de Red (Net)** | Aislamiento de pila de red | Otorga una interfaz de red, tabla de rutas y puertos independientes. | Tiene sus propias interfaces de red virtuales y puertos libres para abrir sin conflictos con la máquina host. |
| **Cgroup (256 MB)** | Limitación de recursos de hardware | Define la cuota máxima de memoria RAM utilizable. | El sistema limita el consumo a 256 MB. Si el servidor sobrepasa esta cuota, el kernel ejecuta el **OOM Killer** y detiene el proceso inmediatamente. |



---

### 3. Predicción de una condición de carrera


## Semana 3

### ANTES DE LA CLASE: Procesos Padre e Hijo
* **Relación Padre e Hijo (`evidencias/hijo.txt`):**
  Al analizar los procesos capturados mediante `ps -ef | grep java`:
  * **Proceso Padre (`ServidorPedidos`):** Se ejecuta bajo el **PID `347571`** (creado desde la terminal con PPID `324317`).
  * **Proceso Hijo (`GeneradorPedidos`):** Se ejecuta con su propio **PID `352960`**.
  En la jerarquía de Linux, cuando el Servidor lanza al Generador usando `ProcessBuilder`, el kernel le asigna al proceso hijo el **PPID** correspondiente al PID del Servidor.

* **¿Qué pasaría si quitaras el `waitFor()`?**
  Si se elimina la línea `hijo.waitFor()`, el proceso padre (`ServidorPedidos`) no esperará a que el hijo termine. El padre continuará, imprimirá su mensaje de cierre y terminará de inmediato. Por su parte, el hijo (`GeneradorPedidos`) seguirá corriendo en segundo plano y, al quedarse sin un proceso padre activo, se convertirá en un **proceso huérfano** (*orphan*), siendo adoptado automáticamente por `systemd` (PID 1).

* **¿Por qué el hijo no puede modificar una variable del servidor?**
  Esto se debe al **aislamiento del espacio de memoria virtual** del sistema operativo. Cuando un proceso padre crea un proceso hijo, el kernel le asigna una tabla de páginas de memoria totalmente independiente. La Unidad de Gestión de Memoria (MMU) impide estrictamente que un proceso escriba en la memoria asignada a otro proceso.

# Avance del proyecto

## 1. ¿Qué es un contenedor y por qué no es una máquina virtual?

Un contenedor es una forma de ejecutar una aplicación de manera aislada de otros programas. Contiene la aplicación y los elementos que necesita para funcionar, como sus bibliotecas y dependencias. No es una máquina virtual porque no necesita ejecutar un sistema operativo completo independiente, sino que comparte el kernel del sistema operativo del equipo anfitrión. Por eso, normalmente los contenedores son más ligeros y rápidos de iniciar que las máquinas virtuales.

## 2. ¿Qué guarda el sistema operativo en el descriptor de un proceso y para qué sirve?

El sistema operativo mantiene información de cada proceso en una estructura llamada descriptor de proceso. En ella guarda datos como:

* El identificador del proceso (`PID`)
* Su estado
* Los registros de la CPU
* La información necesaria para administrar la memoria y los recursos que tiene abiertos

Esta información le permite al sistema operativo controlar la ejecución de los procesos, cambiar entre ellos y administrar los recursos del equipo.

## 3. ¿Qué datos tiene un pedido en mi dominio y por qué los elegí?

Mi proyecto está basado en una farmacia. Cada pedido tiene un identificador, el nombre del producto y la cantidad solicitada. Elegí estos datos porque permiten identificar cada pedido, conocer qué medicamento se necesita y determinar cuántas unidades se deben entregar.

Además, el formato `ID;PRODUCTO;CANTIDAD` facilita guardar los pedidos en archivos de texto y permite que posteriormente el servidor central pueda leerlos y convertirlos nuevamente en objetos de Java.

# Avance realizado

* Creé la clase `Pedido.java` con sus atributos, constructor, métodos getters y método `toString()`.
* Preparé el catálogo de productos en `datos/catalogo.txt`, con ocho productos y existencias bajas para las futuras pruebas del inventario.
* Adapté el generador para producir pedidos que utilicen productos incluidos en el catálogo.
---
# Bitácora — Semana 4: Procesos, hilos y memoria

## Antes de la clase

### 1. Estados de un hilo

En el sistema de pedidos de DanyNetwork, un hilo puede pasar por diferentes estados durante la atención de un pedido:

* **NEW (nuevo):** Se crea el hilo encargado de atender el pedido, pero todavía no se ha iniciado.
* **RUNNABLE (ejecutable):** El hilo se inicia con `start()` y puede estar ejecutándose o esperando tiempo de CPU.
* **BLOCKED (bloqueado):** Puede ocurrir si intenta entrar a una sección sincronizada cuyo bloqueo está ocupado por otro hilo.
* **WAITING (esperando):** Puede ocurrir cuando el hilo espera indefinidamente una acción de otro hilo, por ejemplo, mediante `join()`.
* **TIMED_WAITING (espera temporizada):** Ocurre cuando el hilo ejecuta `Thread.sleep()`, porque debe esperar un tiempo determinado.
* **TERMINATED (terminado):** El hilo acaba de procesar el pedido y termina su ejecución.

En DanyNetwork, un hilo puede comenzar en estado `NEW`, pasar a `RUNNABLE` al iniciarse, entrar en `TIMED_WAITING` durante la simulación de la atención y finalmente llegar a `TERMINATED`.

---

### 2. Stack, heap y recursos compartidos

| Elemento | Ubicación o tipo | Explicación |
| --- | --- | --- |
| **Variable local `cantidad`** | Stack del hilo | Cada ejecución del método que la declara tiene su propio contexto de variables locales. |
| **Objeto `Pedido`** | Heap | El objeto se crea dinámicamente y puede ser referenciado por el hilo que lo procesa. |
| **Variable estática `piezasVendidas`** | Heap, asociada a la clase | Es compartida por los hilos que acceden a ella. |
| **Archivo de registro abierto** | Recurso del sistema operativo | El programa puede mantener un descriptor de archivo para escribir información. |

Cada hilo tiene su propia pila de ejecución (*Stack*). En cambio, los objetos creados dinámicamente (*Heap*) y los campos estáticos compartidos pueden ser accedidos por distintos hilos, según las referencias que tengan.

---

### 3. Predicción de una condición de carrera

Si dos hilos ejecutan al mismo tiempo la instrucción:

java
piezasVendidas = piezasVendidas + 1;

Puede ocurrir una **condición de carrera** porque la operación incluye leer el valor, sumarle uno y escribir el resultado. Estas acciones no forman una operación atómica.

Por ejemplo, si el valor inicial es `10`, ambos hilos pueden leer `10` y calcular `11`. Si los dos escriben `11`, el contador termina en `11` en vez de `12`.

Por esta razón, el contador puede mostrar menos incrementos que los esperados. Sin embargo, el resultado depende de la planificación de los hilos y no necesariamente fallará en todas las ejecuciones.

---

## Durante la clase

### 4. Implementación concurrente

El servidor de pedidos de DanyNetwork recibe líneas con el formato `ID;PRODUCTO;CANTIDAD`. Cada pedido válido se procesa en un hilo independiente. El servidor registra la hora de recepción, el inicio y el final de la atención.

### 5. Experimento de concurrencia

Se ejecuta el generador con 1000 pedidos y se conecta su salida al servidor mediante una tubería. La prueba se repite cinco veces para observar si el contador compartido pierde incrementos.

Se registran los resultados reales de cada ejecución, sin asumir que necesariamente habrá una diferencia.

### 6. Evidencia de procesos e hilos

Durante el procesamiento se ejecuta el comando:

bash
ps -o pid,nlwp,stat,cmd -C java
para observar los procesos Java, el número de hilos y su estado. La salida se guarda en `evidencias/hilos.txt`.

---

## Resultados de las cinco ejecuciones

Ejecuté cinco veces el generador de pedidos con 1000 pedidos por ejecución, conectándolo al servidor mediante una tubería en Kali Linux.

| Ejecución | Pedidos recibidos | Piezas según el contador |
| :---: | :---: | :---: |
| 1 | 1000 | 999 |
| 2 | 1000 | 996 |
| 3 | 1000 | 999 |
| 4 | 1000 | 998 |
| 5 | 1000 | 998 |

En todas las ejecuciones, el servidor recibió los 1000 pedidos. Sin embargo, el contador compartido terminó con valores entre 996 y 999.

Esto demuestra que se pueden perder incrementos cuando varios hilos modifican una variable compartida sin sincronización. La operación de incrementar el contador no es atómica y puede ser interrumpida por la ejecución de otro hilo.

---

## Conclusión del experimento

La concurrencia permite atender varios pedidos simultáneamente en DanyNetwork, pero también puede producir inconsistencias en los datos compartidos. Para evitar esta condición de carrera se podría utilizar `synchronized` o `AtomicInteger`. En esta práctica se mantuvo el contador sin protección para observar el problema.

# Avance del proyecto

**Proyecto:** DanyNetwork — Semana 4

Durante esta semana adapté el servidor de pedidos de DanyNetwork para atender solicitudes concurrentemente.

El sistema utiliza dos procesos Java: `GeneradorPedidos` y `ServidorPedidos`. Ambos se comunican mediante una tubería anónima. El generador produce pedidos con el formato `ID;PRODUCTO;CANTIDAD`, mientras que el servidor crea un hilo para procesar cada pedido.

Cada hilo convierte la información recibida en un objeto `Pedido`, simula su atención y muestra los datos mediante el método `toString()`.

---

## Diferencia entre proceso e hilo

Un **proceso** tiene su propio espacio de memoria y recursos administrados por el sistema operativo. Un **hilo** es una unidad de ejecución dentro de un proceso y comparte memoria y recursos con los demás hilos de ese mismo proceso.

---

## Razones para utilizar hilos

1. **Atención concurrente:** Los hilos permiten atender pedidos al mismo tiempo. En la prueba de diez pedidos con una espera de dos segundos, las atenciones comenzaron casi simultáneamente y finalizaron aproximadamente dos segundos después.
2. **Uso compartido de memoria:** Los hilos permiten compartir objetos y variables dentro del servidor sin establecer una nueva comunicación entre procesos para cada pedido. Esta característica facilita la atención concurrente, pero exige controlar el acceso a los datos compartidos.

---

## Resultados del contador compartido

| Ejecución | Pedidos recibidos | Contador |
| :---: | :---: | :---: |
| 1 | 1000 | 999 |
| 2 | 1000 | 996 |
| 3 | 1000 | 999 |
| 4 | 1000 | 998 |
| 5 | 1000 | 998 |

---

## Hipótesis

Los valores inferiores a 1000 se deben a que varios hilos pueden leer y modificar simultáneamente la variable `piezasVendidas`. Como la operación de incremento no está sincronizada, algunos resultados se sobrescriben y se pierden incrementos.

---

## Conclusión del avance

DanyNetwork pasó de recibir y registrar pedidos a procesarlos concurrentemente. Se conservaron las funcionalidades previas del proyecto y se incorporaron hilos, medición de tiempos y observación de condiciones de carrera.

## Semana 5

### Bloque 1: Condición de Carrera en Tienda de Equipos de Red

#### 1. Tabla de intercalado con sobreventa
* **Stock inicial en memoria:** `3` unidades de antena NanoStation.
* **Pedidos concurrentes:** Hilo A (pide 2 unidades) e Hilo B (pide 2 unidades).

| Instante | Hilo A (Pedido de 2 Nanos) | Hilo B (Pedido de 2 Nanos) | Stock en Memoria |
|---|---|---|---|
| **1** | Consulta si `3 >= 2` -> **Verdadero** | | **3** |
| **2** | | Consulta si `3 >= 2` -> **Verdadero** | **3** |
| **3** | Descuenta `3 - 2` -> Guarda **1** en su registro | | **3** |
| **4** | | Descuenta `3 - 2` -> Guarda **1** en su registro | **3** |
| **5** | Confirma la venta A | | **1** |
| **6** | | Confirma la venta B | **1** *(¡Número imposible!)* |

* **Número imposible resultante:** El stock final en memoria queda en **`1`**.
* **Por qué es imposible:** Había físicamente 3 antenas Nano en el almacén y salieron 4 en total por las dos ventas, pero el inventario matemático final reflejó 1 unidad fantasma que nunca existió.

#### 2. Sección crítica
* **Dónde empieza y dónde termina:** Empieza estrictamente en el momento en el que el servidor realiza la consulta o validación de la existencia y termina justo al finalizar la operación de descuento del inventario. La consulta y el descuento forman un bloque indivisible.

#### 3. El costo en el negocio
* **Si el inventario dice que hay stock (ej. 3) y no hay ninguno:** Genera una sobreventa crítica, clientes furiosos, cancelación de instalaciones de red ya programadas y pérdida de reputación.
* **Si el inventario dice que hay 0 y en realidad hay 3:** Genera pérdida de ventas y clientes frustrados porque la tienda web rechaza pedidos cuando físicamente sí hay mercancía en bodega.

---

### Bloque 2: Diagnóstico Experimental de Concurrencia

#### Tabla de corridas experimentales
| Corrida | Confirmadas | Rechazadas | Existencia final | Cuadra? |
|---|---|---|---|---|
| **1** | 10 | 0 | 9 | `false` |
| **2** | 10 | 0 | 8 | `false` |
| **3** | 10 | 0 | 7 | `false` |
| **4** | 10 | 0 | 8 | `false` |
| **5** | 10 | 0 | 7 | `false` |

#### Análisis de resultados
1. **Síntoma obtenido:** Sobreventa por pérdida de actualizaciones debido a condiciones de carrera. Se observa con mayor claridad en la **Corrida 3 y 5**, donde a pesar de confirmarse 10 ventas, la existencia final quedó en `7` en lugar de `0`.
2. **Costo en el negocio:** Incumplimiento de contratos de instalación, pérdida de confianza y la obligación de reembolsar o reabastecer de emergencia equipo escaso.

# Semana 5 — Inventario compartido y condición de carrera

**Proyecto:** DanyNetwork

---

## ¿Qué es una condición de carrera?

Una **condición de carrera** ocurre cuando varios hilos acceden y modifican información compartida al mismo tiempo y el resultado depende del orden en que se ejecutan.

En DanyNetwork, varios pedidos pueden consultar la misma existencia disponible antes de que alguno actualice el inventario. Esto puede provocar que se confirmen más ventas de las que realmente permite el stock.

---

## Sección crítica del servidor

La sección crítica está dentro del método `vender()` de `GestorInventario.java`, que es llamado por los hilos de `ServidorPedidos.java`.

java
Integer disponible = existencias.get(producto);

if (disponible >= cantidad) {
    Thread.sleep(1);
    existencias.put(producto, disponible - cantidad);
    ventasConfirmadas++;
}

El problema es que la lectura, validación y actualización de las existencias no están protegidas como una sola operación.

---

## Tabla de intercalado

Ejemplo con seis routers disponibles:

| Paso | Hilo A (4 routers) | Hilo B (3 routers) |
| :---: | --- | --- |
| **1** | Lee 6 disponibles | |
| **2** | | Lee 6 disponibles |
| **3** | Verifica que puede vender 4 | |
| **4** | | Verifica que puede vender 3 |
| **5** | Actualiza existencia a 2 | |
| **6** | | Actualiza existencia a 3 |
| **7** | Confirma la venta | Confirma la venta |

Ambos hilos confirman siete unidades en total, aunque solamente había seis.

---

## Resultados experimentales

En la prueba de 20 pedidos no se observó ningún descuadre.

En la prueba de 1000 pedidos se obtuvieron los siguientes resultados:

* **Pedidos recibidos:** 1000
* **Confirmados según inventario:** 28
* **Rechazados según inventario:** 968
* **Confirmados registrados:** 28
* **Eliminadores:** 12 iniciales, 16 confirmados, existencia final 0 y descuadre de +4
* **Ponchadoras:** 15 iniciales, 17 confirmadas, existencia final 0 y descuadre de +2

Se observaron seis unidades de descuadre entre ambos productos. Además, los contadores registraron 996 pedidos en total, aunque el servidor recibió 1000.

---

## ¿Por qué es diferente de otros errores?

A diferencia de los errores de sintaxis o de lógica secuencial, una condición de carrera puede aparecer solamente en algunas ejecuciones. El resultado depende de cómo el sistema operativo distribuye el tiempo de CPU entre los hilos.

Esto hace que el error sea difícil de reproducir y depurar.

---

## Posibles soluciones

Tres alternativas técnicas para evitar la condición de carrera son:

1. **`synchronized`:** Permite proteger el método o bloque crítico mediante exclusión mutua.
2. **`ReentrantLock`:** Permite controlar explícitamente el acceso a la sección crítica.
3. **Actualizaciones atómicas:** Pueden proteger contadores; para coordinar correctamente la validación y descuento de inventario se necesitaría una estrategia atómica para toda la operación.

Considero que `synchronized` es la opción más adecuada para este proyecto porque permite proteger el método `vender()` con cambios mínimos.

---

## Conclusión

Logré integrar el inventario de DanyNetwork al servidor concurrente y demostrar que las ventas simultáneas pueden generar inconsistencias en las existencias y en los contadores.

La condición de carrera se conserva intencionalmente para realizar la comparación antes y después de implementar exclusión mutua en la siguiente semana.

---

## Semana 6

### Bloque 1: Mecanismos de Sincronización
1. **Por qué la bandera `boolean ocupado` no funciona:**
   El intento de usar una variable booleana como candado no garantiza exclusión mutua porque la verificación y la actualización no ocurren como una operación atómica. Entre la lectura del `while (ocupado)` y la asignación `ocupado = true`, el SO puede intercalar hilos.
2. **Relación con la semana 2:**
   Un ciclo vacío consume ~100% de CPU (Estado R), mientras que un `Thread.sleep` o espera bloqueada consume ~0% (Estado S).
3. **Decisión de mecanismo:**
   * Usaré `synchronized` en el método `vender` de `GestorInventario.java` para garantizar exclusión mutua estricta y liberación automática ante excepciones.
   * Usaré `Semaphore(N)` cuando se requiera controlar el acceso a un número limitado de recursos concurrentes (ej. limitar a 4 las conexiones simultáneas de atención de solicitudes).

---

### Bloque 2: Implementación y Validación de Sincronización

#### Tabla de Comparación (Antes vs Después)
| Corrida | Antes: confirmadas | Antes: final | Después: confirmadas | Después: final | ¿CUADRA? |
|---|---|---|---|---|---|
| **1** | 18 (Varía) | 0 (Error) | 10 | 0 | **true** |
| **2** | 25 (Varía) | -15 (Inconsistente) | 10 | 0 | **true** |
| **3** | 12 (Varía) | -2 (Inconsistente) | 10 | 0 | **true** |
| **4** | 30 (Varía) | -20 (Inconsistente) | 10 | 0 | **true** |
| **5** | 19 (Varía) | -9 (Inconsistente) | 10 | 0 | **true** |

#### Delimitación de la Sección Crítica (`synchronized`)
java
public synchronized boolean vender(String producto, int cantidad) {
    Integer disponible = existencias.get(producto); // Inicio: Lectura del estado
    if (disponible == null) return false;

    if (disponible >= cantidad) {
        try { Thread.sleep(1); } catch (InterruptedException e) { }

        existencias.put(producto, disponible - cantidad); // Escritura/Actualización
        ventasConfirmadas++;
        return true;
    }

    ventasRechazadas++;
    return false;
} 

# Avance del proyecto — Semana 6

**Proyecto:** DanyNetwork

---

## Exclusión mutua

La **exclusión mutua** permite que solamente un hilo a la vez ejecute una sección crítica. Una solución correcta debe garantizar tres condiciones fundamentales:
1. **Exclusión mutua**
2. **Progreso**
3. **Espera acotada**

---

## Mecanismo utilizado

Elegí `synchronized` en el método `vender()` de `GestorInventario.java`, para proteger conjuntamente:
* La lectura de existencias.
* La validación de disponibilidad.
* El descuento de productos.
* La actualización de los contadores.

---

## Comparación antes y después

### Semana 5 — Sin protección:
* **1000** pedidos recibidos.
* **28** ventas confirmadas.
* **968** rechazadas contabilizadas.
* **6** unidades de descuadre total.
* **4** operaciones perdidas en los contadores.

### Semana 6 — Con protección (`synchronized`):
* **Prueba de 50 cajeros y 10 piezas:** Cinco ejecuciones totalmente correctas.
* **Cada ejecución:** 10 ventas confirmadas, 40 rechazadas y existencia final en 0.
* **Servidor completo:** 200 pedidos recibidos.
* **28** pedidos confirmados y **172** rechazados.
* **Descuadre de inventario:** **0** en los ocho productos.

Los resultados muestran que proteger toda la operación de venta evita las inconsistencias observadas en las pruebas anteriores.

---

## Tamaño de la sección crítica

* **Candado demasiado pequeño:** Si se protege únicamente la escritura, dos hilos todavía pueden consultar las mismas existencias al mismo tiempo y confirmar ventas incorrectas.
* **Candado demasiado grande:** Si se protege todo el procesamiento de un pedido (incluyendo operaciones independientes), los demás hilos pueden permanecer bloqueados innecesariamente perdiendo concurrencia.

> **Regla general:** Proteger toda la operación compartida que debe ser indivisible, evitando bloquear trabajo que no necesita exclusión mutua.

*Pendiente:* Ejecutar y registrar ambos casos para documentarlos como experimentos reales y no solamente como explicación teórica.

---

## Semáforo

DanyNetwork puede representar tres estaciones de preparación mediante `Semaphore(3)`. Cada pedido adquiere un permiso (`acquire()`) al ocupar una estación y lo libera (`release()`) cuando termina.

Esto limita la cantidad de pedidos preparados simultáneamente sin restringir todas las ventas a un solo hilo.

# Evidencias experimentales — Semana 6

**Proyecto:** DanyNetwork

---

## 1. Inventario protegido con exclusión mutua

Se utilizó `synchronized` en el método `vender()` de `GestorInventario.java`, protegiendo en un mismo bloque atómico la consulta, validación, descuento de existencias y actualización de contadores.

La solución se basa en tres propiedades de sincronización: **exclusión mutua**, **progreso** y **espera acotada**.

### Resultados antes de la protección (Semana 5):
* **1000** pedidos recibidos.
* **28** ventas confirmadas y **968** rechazadas contabilizadas.
* **6** unidades de descuadre total.
* **4** operaciones perdidas en los contadores.

### Resultados después de la protección (Semana 6):
* **Prueba de 50 cajeros y 10 piezas:** Cinco pruebas ejecutadas; todas terminaron totalmente correctas.
* **Resultado por prueba:** 10 ventas confirmadas, 40 rechazadas y existencia final en **0**.
* **Servidor completo:** 200 pedidos recibidos, 28 confirmados y 172 rechazados.
* **Consistencia:** Los ocho productos del catálogo terminaron con un descuadre de **0**.

---

## 2. Experimento: candado demasiado pequeño

Se protegió únicamente la escritura del stock, dejando la lectura fuera del candado. Como consecuencia, los 50 hilos consultaron las mismas 10 piezas disponibles antes de aplicar la actualización.

### Resultados del experimento:
* **Stock inicial:** 10
* **Ventas confirmadas:** 50
* **Stock final:** 9
* **Stock esperado:** −40
* **Descuadre total:** +49

> **Conclusión:** El candado debe proteger la operación completa de lectura, validación y modificación. Proteger únicamente la escritura no evita que los hilos tomen decisiones basadas en información desactualizada.

---

## 3. Experimento: candado demasiado grande

Se midió el rendimiento comparando 20 hilos ejecutando una tarea simulación de 100 ms de duración bajo dos enfoques:

| Modalidad | Tiempo de ejecución |
| :--- | :---: |
| **Todo el trabajo sincronizado** | 2026 ms |
| **Trabajo independiente sin bloqueo** | 105 ms |

La ejecución con el candado sobredimensionado tardó aproximadamente **19.3 veces más** que la ejecución concurrente óptima.

> **Conclusión:** No se deben bloquear operaciones independientes. La sección crítica debe ser lo suficientemente amplia para garantizar la consistencia de los datos, pero no más grande de lo estrictamente necesario.

---

## 4. Semáforo para estaciones de preparación

Se implementó `EstacionesPreparacion.java` utilizando un `Semaphore(3)` para simular la capacidad limitada de tres estaciones de preparación de pedidos.

### Resultados:
* **Pedidos procesados:** 10
* **Ocupación máxima simultánea:** 3 estaciones
* **Estaciones libres al finalizar:** 3

El semáforo permitió regular el acceso concorrente a un recurso físico limitado, mientras que `synchronized` protegió la integridad lógica del inventario.

---

## Conclusión general

La Semana 6 permitió corregir las condiciones de carrera detectadas anteriormente y comprobar de forma experimental la importancia de delimitar correctamente los mecanismos de sincronización:
1. El inventario protegido mantuvo una consistencia de **0 descuadres** en todas las ejecuciones.
2. El semáforo limitó con precisión la capacidad máxima de las estaciones de atención.

# Semana 7 - Bloqueos y Sincronización (U2)

## Bloque 1: Las cuatro condiciones de Coffman y Deadlock

### 1. Escenario de Interbloqueo en DanyNetwork
* En el servidor de ventas de videovigilancia (DanyNetwork), se procesan transacciones que impactan existencias en inventario (`GestorInventario` - Candado 1) y registros de auditoría (`RegistroLog` - Candado 2). Si dos hilos solicitan acceso en orden inverso, ocurre un interbloqueo (*deadlock*):
  * **Hilo A:** Adquiere Inventario -> Pide Log (Se bloquea esperando a B).
  * **Hilo B:** Adquiere Log -> Pide Inventario (Se bloquea esperando a A).

### Diagrama de Intercalación Fallida

Hilo A (Pedido NVR)                    Hilo B (Reporte Auditoría)
--------------------                   --------------------------
Toma candado INVENTARIO                Toma candado LOG
   │                                      │
   ▼                                      ▼
Pide candado LOG                       Pide candado INVENTARIO
   │                                      │
   └──► BLOQUEADO (espera a B)            └──► BLOQUEADO (espera a A)

---

## Bloque 2: Diagnóstico de Interbloqueo (jstack)

Fragmento clave extraído de `evidencias/jstack_bloqueo_s07.txt` que demuestra el interbloqueo real:

"hilo-1" #20 [18671] prio=5 os_prio=0 ... java.lang.Thread.State: BLOCKED (on object monitor)
        at PruebaBloqueo.lambda$main$0(PruebaBloqueo.java:16)
- waiting to lock <0x000000077a4142e0> (a java.lang.Object)
- locked <0x000000077a4142d0> (a java.lang.Object)

"hilo-2" #21 [18672] prio=5 os_prio=0 ... java.lang.Thread.State: BLOCKED (on object monitor)
        at PruebaBloqueo.lambda$main$1(PruebaBloqueo.java:27)
- waiting to lock <0x000000077a4142d0> (a java.lang.Object)
- locked <0x000000077a4142e0> (a java.lang.Object)

---

## Bloque Extra: Comparativa de Prevención de Deadlocks

| Criterio | Orden global de candados | `tryLock` con timeout |
| :--- | :--- | :--- |
| **Previene o detecta?** | Previene (Evita la espera circular desde el diseño). | Evita/Recupera (Reintenta si el recurso está ocupado mediante tiempo límite). |
| **Qué pasa cuando hay competencia** | Los hilos se bloquean ordenadamente esperando su turno sin consumir CPU. | Los hilos sueltan lo que tienen, esperan un lapso y vuelven a competir. |
| **Costo en rendimiento** | Mínimo (bloqueo nativo eficiente a nivel de monitor). | Mayor (genera sobrecarga si hay muchos hilos reintentando constantemente). |
| **Funciona con código de terceros?** | No (requiere control absoluto sobre el orden de los candados). | Sí (permite abortar la espera si una biblioteca externa retiene el recurso). |
| **Qué problema nuevo introduce** | Ninguno (siempre que se respete estrictamente la jerarquía). | Livelock (si los hilos chocan y reintentan en bucle) y complejidad en los bloques `finally`. |

### Avance del proyecto — Semana 7

#### Interbloqueos en DanyNetwork

Un interbloqueo (*deadlock*) ocurre cuando dos o más hilos esperan indefinidamente recursos que están ocupados por otros hilos.

Las cuatro condiciones necesarias para que ocurra son:

1. **Exclusión mutua:** un recurso solo puede ser utilizado por un hilo a la vez.
2. **Retención y espera:** un hilo mantiene un recurso mientras espera otro.
3. **Sin expropiación:** no se puede retirar forzosamente el candado que posee otro hilo.
4. **Espera circular:** varios hilos forman un ciclo de dependencias entre recursos.

#### Experimento realizado

Se creó `PruebaBloqueo.java` utilizando los recursos INVENTARIO y REGISTRO_VENTAS.

El Cajero-Inventario tomó el primer recurso y esperó el segundo. Simultáneamente, Cajero-Registro tomó el segundo recurso y esperó el primero.

El interbloqueo fue provocado intencionalmente como evidencia académica.

#### Diagnóstico en Linux

Se ejecutaron los comandos:

```bash
ps -p "$PID_BLOQUEO" -o pid,stat,%cpu,etime,cmd
jstack -l "$PID_BLOQUEO"
grep -A 35 "Found one Java-level deadlock" evidencias/jstack_bloqueo_s07.txt
```

La herramienta `jstack` confirmó:

```text
Found one Java-level deadlock:

"Cajero-Inventario":
  waiting to lock monitor
  which is held by "Cajero-Registro"

"Cajero-Registro":
  waiting to lock monitor
  which is held by "Cajero-Inventario"

Found 1 deadlock.
```

#### Comparación entre proceso bloqueado y ocioso

**Proceso bloqueado:**

```text
PID     STAT  %CPU  ELAPSED  CMD
275531  SNl   0.9   00:10   java -cp src PruebaBloqueo
```

**Proceso ocioso:**

[PID     STAT  %CPU  ELAPSED  CMD
279740  SNl   2.0   00:02   java -cp src PruebaOcioso

Ambos procesos pueden aparecer en estado de espera y con poco consumo de CPU. El comando `ps` no permite identificar por sí solo si existe un interbloqueo de hilos Java.

Para distinguirlos se utiliza `jstack`, que muestra qué monitores están retenidos y cuáles esperan los hilos.

#### Prevención aplicada

Se decidió romper la condición de espera circular mediante un orden global de candados:

1. INVENTARIO.
2. REGISTRO_VENTAS.

En el servidor real se comprobó que `inventario.vender()` libera su candado antes de que se ejecute `synchronized(confirmados)`.

Por lo tanto, en esa operación no hay adquisición anidada de ambos candados y no se identificó una espera circular.

#### Conclusión

La práctica permitió provocar, identificar y diagnosticar un interbloqueo intencional. También se comprobó que la ruta de venta del servidor real utiliza los candados por separado, y se documentó una política global para prevenir futuras esperas circulares.
---

# Semana 8

## Antes de la clase:
SIGKILL: no se puede atrapar por que SIGKILL lo ejecuta el kernel sobre el preceso practicamente lo mata, lo deja sin recursos y muere
ORDEN CORRECTO PARA APAGAR:
1. **Bloquear la entrada de nuevas solicitudes:** Cerrar el flujo de lectura (o el socket de red) para rechazar conexiones o pedidos entrantes adicionales.
2. **Concluir las ventas en curso:** Permitir que los hilos activos procesen y validen los pedidos actualmente en memoria sin interrumpir transacciones a la mitad.
3. **Flush de logs y persistencia de estado:** Vaciar los buffers en disco escribiendo todas las transacciones confirmadas en el archivo de auditoría (`RegistroLog`), actualizar los archivos de existencias e inventarios, y cerrar formalmente los descriptores de archivos.
4. **Emisión de informe final y salida:** Imprimir en la consola o log el resumen de ventas procesadas, rechazadas y el estado final del sistema antes de invocar el cierre definitivo del proceso.

TABLA DE MECANISMOS:
| Necesidad | Qué mecanismo uso | Por qué |
| :--- | :--- | :--- |
| **Avisarle a mi servidor que se apague** | Señales (`SIGTERM` / `SIGINT`) | Es una interrupción por software rápida que el kernel entrega al proceso, activando el *shutdown hook* para un cierre ordenado. |
| **Mandarle pedidos desde el generador** | Tuberías anónimas (Pipes `\|`) | Conectan la salida estándar de un proceso padre con la entrada estándar de un proceso hijo en un flujo continuo de bytes en un solo sentido con sincronización gestionada por el kernel. |
| **Que un cajero en otra máquina me mande pedidos** | Sockets de red | Las tuberías están limitadas a procesos emparentados en la misma máquina local; para enviar información a través de la red entre diferentes dispositivos se requieren sockets. |

PEDIDOS PERDIDOS:
**Con SIGTERM:** Se perdieron `0` pedidos (o los estrictamente no iniciados), ya que el servidor completó el vaciado de su cola de trabajo de forma ordenada gracias al cierre limpio.
  * **Con SIGKILL:** Se perdieron una cantidad considerable de pedidos en curso, ya que el proceso fue interrumpido de golpe en plena transacción de inventario sin oportunidad de vaciar el búfer ni generar el reporte final.


# Semana 10
##Antes de la clase 

#### Bloque 1: Cómo reparte el turno el sistema operativo


**Planificador (Scheduler):**

Es el componente del sistema operativo encargado de decidir
qué proceso utilizará el CPU y durante cuánto tiempo,
considerando los procesos disponibles y sus prioridades.

**Quantum:**

Es el tiempo máximo asignado a un proceso antes de que
el sistema operativo pueda retirarle el procesador
para permitir que otro proceso se ejecute.

**Cambio de contexto:**

Es el procedimiento mediante el cual el sistema operativo
guarda el estado de un proceso y recupera el estado de
otro, permitiendo alternar su ejecución.

**Planificación expropiativa:**

Permite que el sistema operativo interrumpa un proceso
sin que este tenga que ceder voluntariamente el CPU.

**Planificación cooperativa:**

El proceso conserva el CPU hasta que termina, se bloquea
o lo cede voluntariamente.

#### 2. Políticas de planificación

| Política | Funcionamiento | Desventaja |
|---|---|---|
| FIFO | Primero en llegar, primero en salir | Efecto convoy |
| SJF | Primero el trabajo más corto | Posible inanición |
| Round Robin | Turnos mediante un quantum | Más cambios de contexto |
| Prioridades | Primero el trabajo más prioritario | Posible inanición |

**Efecto convoy:**

Ocurre cuando un trabajo de larga duración provoca que
otros trabajos más cortos tengan que esperar.

**Inanición:**

Ocurre cuando un proceso espera indefinidamente porque
otros trabajos reciben continuamente mayor prioridad.

**Envejecimiento (Aging):**

Es una técnica que aumenta gradualmente la prioridad
de los procesos que llevan mucho tiempo esperando,
evitando que sean ignorados indefinidamente.


#### 3. Comparación de políticas de planificación

Se consideran cuatro pedidos que llegan en el instante
cero, con las siguientes duraciones:

| Pedido | Duración | Llegada |
|---|---:|---:|
| P1 | 8 | 0 |
| P2 | 2 | 0 |
| P3 | 4 | 0 |
| P4 | 1 | 0 |

**A. Política FIFO**

Orden de ejecución: P1, P2, P3, P4.

| Pedido | Empieza | Termina | Espera |
|---|---:|---:|---:|
| P1 | 0 | 8 | 0 |
| P2 | 8 | 10 | 8 |
| P3 | 10 | 14 | 10 |
| P4 | 14 | 15 | 14 |

Espera promedio:

(0 + 8 + 10 + 14) / 4 = 8

Retorno promedio:

(8 + 10 + 14 + 15) / 4 = 11.75

El pedido más perjudicado es P4, ya que debe esperar
14 unidades de tiempo a pesar de ser el más corto.

**B. Política SJF**

Orden de ejecución: P4, P2, P3, P1.

| Pedido | Empieza | Termina | Espera |
|---|---:|---:|---:|
| P4 | 0 | 1 | 0 |
| P2 | 1 | 3 | 1 |
| P3 | 3 | 7 | 3 |
| P1 | 7 | 15 | 7 |

Espera promedio:

(0 + 1 + 3 + 7) / 4 = 2.75

Retorno promedio:

(1 + 3 + 7 + 15) / 4 = 6.50

El pedido más perjudicado es P1, debido a que tiene
la mayor duración y debe esperar a que terminen los
tres pedidos más cortos.

**C. Política Round Robin (Quantum = 2)**

Cada pedido puede utilizar como máximo dos unidades
de tiempo por turno.

Secuencia de ejecución:

P1: 0-2
P2: 2-4
P3: 4-6
P4: 6-7
P1: 7-9
P3: 9-11
P1: 11-13
P1: 13-15

| Pedido | Termina | Espera | Retorno |
|---|---:|---:|---:|
| P1 | 15 | 7 | 15 |
| P2 | 4 | 2 | 4 |
| P3 | 11 | 7 | 11 |
| P4 | 7 | 6 | 7 |

Espera promedio:

(7 + 2 + 7 + 6) / 4 = 5.50

Retorno promedio:

(15 + 4 + 11 + 7) / 4 = 9.25

Los pedidos P1 y P3 presentan los mayores tiempos
de espera acumulada.

**D. Tabla comparativa final**

| Política | Espera promedio | Retorno promedio | Perjudicado |
|---|---:|---:|---|
| FIFO | 8.00 | 11.75 | P4 |
| SJF | 2.75 | 6.50 | P1 |
| Round Robin (q=2) | 5.50 | 9.25 | P1 y P3 |

**Conclusión de la comparación:**

SJF obtiene el menor tiempo de espera promedio, seguido
por Round Robin y finalmente FIFO.

Sin embargo, SJF puede perjudicar a los trabajos grandes,
mientras que Round Robin permite que todos los procesos
reciban tiempo de CPU de manera periódica.

La elección de una política depende de los objetivos
del sistema y de los trabajos que deben atenderse.




#### 4. Selección de políticas para mi negocio

**Descripción del negocio:**

Mi negocio se dedica a la comercialización de equipos de
redes y telecomunicaciones, incluyendo routers, switches,
antenas inalámbricas, cámaras de seguridad, cableado
estructurado y accesorios de conectividad.

Además de recibir y preparar pedidos, el negocio realiza
actividades administrativas, como facturación, cotizaciones,
aclaraciones de pagos, atención de garantías y resolución
de incidencias relacionadas con los clientes.

Por esta razón, considero que una sola política de
planificación no sería suficiente para organizar todas
las actividades del negocio.

**Políticas seleccionadas: FIFO y Prioridades.**

**1. FIFO (First In, First Out)**

Esta política sería utilizada para procesar las operaciones
habituales, respetando el orden en que fueron solicitadas.

Ejemplos:

- Preparación de pedidos de equipos.
- Ventas de productos.
- Elaboración de cotizaciones.
- Solicitudes normales de atención.

**Ventaja:**

Permite conservar un orden de atención comprensible
y justo para los clientes.

**Desventaja:**

Una operación que requiere mucho tiempo puede retrasar
a las siguientes, incluso si son más sencillas.

**2. Planificación por prioridades**

Esta política sería utilizada para gestionar las
operaciones que requieren atención preferente debido
a su urgencia o impacto en el cliente.

Ejemplos:

- Corrección urgente de facturas.
- Aclaración de pagos que impiden entregar mercancía.
- Incidencias que afectan una entrega comprometida.
- Problemas administrativos que requieren solución inmediata.

**Ventaja:**

Permite resolver situaciones importantes sin obligarlas
a esperar detrás de todas las operaciones normales.

**Desventaja:**

Los trabajos de baja prioridad podrían esperar demasiado
si constantemente llegan solicitudes urgentes.

Para solucionar este problema se podría implementar
envejecimiento, aumentando gradualmente la prioridad
de las solicitudes que llevan más tiempo esperando.

**Ejemplo aplicado al negocio:**

Supongamos que existen las siguientes solicitudes:

| Solicitud | Operación | Prioridad |
|---|---|---|
| P1 | Venta de 5 routers | Normal |
| P2 | Cotización de cable UTP | Normal |
| P3 | Corregir factura que impide una entrega | Alta |
| P4 | Venta de una cámara IP | Normal |

Con FIFO se respetaría el orden P1, P2, P3 y P4.

Con planificación por prioridades, P3 podría atenderse
antes que las solicitudes normales pendientes, debido
al impacto que representa para el cliente.

Una vez resuelta la incidencia, continuarían las
operaciones normales de acuerdo con su orden de llegada.

**Conclusión:**

Considero que combinar FIFO y planificación por prioridades
es una alternativa adecuada para mi negocio.

FIFO permitiría mantener el orden de las ventas, pedidos
y cotizaciones, mientras que la planificación por
prioridades facilitaría resolver problemas administrativos
y situaciones urgentes.

Esto permitiría administrar mejor los recursos disponibles,
reducir los tiempos de respuesta ante incidencias y ofrecer
un servicio más eficiente.

También sería importante aplicar envejecimiento para evitar
que las solicitudes normales sean desplazadas indefinidamente
por nuevas operaciones urgentes.

**Nota:**

La selección anterior representa una propuesta de aplicación
al negocio. Para el desarrollo práctico del servidor Java
se implementarán FIFO y SJF, conforme a los requerimientos
de la actividad.




#### 5. Cambios de contexto del servidor

**Objetivo:**

Analizar cómo Linux administra la ejecución de mi servidor
Java y observar los cambios de contexto cuando recibe
múltiples pedidos.

**Primera prueba: servidor en espera**

Se inició el servidor utilizando:

`java -cp src ServidorPedidos`

Posteriormente se obtuvo su PID mediante:

`pgrep -af '[S]ervidorPedidos'`

PID obtenido: 42978

Para consultar los cambios de contexto se ejecutó:

`grep ctxt /proc/42978/status`

| Tipo de cambio | Cantidad |
|---|---:|
| Voluntarios | 1 |
| No voluntarios | 0 |

**Segunda prueba: servidor con carga**

Se generaron 50 pedidos mediante GeneradorPedidos.java
y se enviaron al servidor utilizando una tubería anónima.

Para medir la ejecución se utilizó:

`java -cp src GeneradorPedidos 50 | /usr/bin/time -v -o evidencias/contexto50.txt java -cp src ServidorPedidos > evidencias/pedidos50.txt 2>&1`

**Resultados obtenidos:**

| Tipo de cambio | Cantidad |
|---|---:|
| Voluntarios | 2237 |
| No voluntarios | 27 |
| Total | 2264 |

**Análisis de resultados:**

Durante la ejecución completa se registraron 2237 cambios
de contexto voluntarios y 27 involuntarios.

Los cambios voluntarios representaron aproximadamente
el 98.81% del total, mientras que los involuntarios
representaron el 1.19%.

Esto equivale a aproximadamente 83 cambios voluntarios
por cada cambio involuntario.

La elevada proporción de cambios voluntarios es
compatible con un servidor que realiza operaciones
de entrada, salida, espera y sincronización entre hilos.

Los cambios involuntarios indican que también hubo
ocasiones en las que el sistema operativo retiró
el procesador para permitir la ejecución de otros
procesos o hilos.

La primera medición corresponde al hilo principal,
mientras que la segunda se obtuvo mediante la
herramienta time durante la ejecución completa.
Por esta razón, las cifras no son directamente
comparables.

**Conclusión:**

La práctica permitió observar cómo Linux administra
la ejecución de un programa Java que atiende
múltiples pedidos utilizando hilos.

Los resultados muestran un predominio de cambios
voluntarios sobre los involuntarios.

Sin embargo, estas mediciones por sí solas no
permiten determinar si el rendimiento del servidor
es óptimo. Para ello sería necesario analizar
también el consumo de CPU y los tiempos de respuesta.

#### 6. Implementación práctica: planificador FIFO y SJF

**Objetivo:**

Implementar un planificador de pedidos en Java utilizando las políticas FIFO y SJF, incorporando sincronización entre hilos mediante `wait()` y `notifyAll()`, y comparar los tiempos de espera obtenidos durante el procesamiento de pedidos.

**Desarrollo:**

Se modificó el servidor `ServidorPedidos.java` para incorporar la clase `PlanificadorPedidos.java`, encargada de administrar una cola de pedidos pendientes.

Se implementaron dos políticas:

- **FIFO:** atiende los pedidos respetando el orden de llegada.
- **SJF:** selecciona primero el pedido que tiene la menor cantidad de unidades por procesar.

Para realizar el procesamiento se utilizaron dos trabajadores concurrentes.

También se incorporaron mecanismos de sincronización:

- `synchronized` para proteger las operaciones sobre la cola.
- `wait()` para suspender a los trabajadores cuando no existen pedidos disponibles.
- `notifyAll()` para despertar a los trabajadores cuando llegan nuevos pedidos.
- `cerrar()` para notificar el cierre del planificador y permitir que los trabajadores terminen correctamente.

**Pruebas iniciales:**

Se realizaron pruebas con cinco pedidos para comprobar el funcionamiento de ambas políticas.

| Métrica | FIFO | SJF |
|---|---:|---:|
| Pedidos atendidos | 5 | 5 |
| Espera promedio | 485.4 ms | 412.2 ms |
| Espera máxima | 1011 ms | 1008 ms |

Estas pruebas permitieron comprobar que ambas políticas procesaban los pedidos y generaban sus estadísticas.

**Prueba comparativa con 50 pedidos:**

Para realizar una comparación más justa, se generó un archivo con 50 pedidos aleatorios y se utilizó la misma carga de trabajo para ejecutar ambas políticas.

Archivo de entrada: `evidencias/carga50.txt`

Resultados:

| Métrica | FIFO | SJF |
|---|---:|---:|
| Pedidos atendidos | 50 | 50 |
| Espera promedio | 7238.06 ms | 5645.16 ms |
| Espera máxima | 15026 ms | 14850 ms |

**Análisis de resultados:**

En esta ejecución, FIFO obtuvo un tiempo de espera promedio de 7238.06 ms, mientras que SJF registró 5645.16 ms.

La diferencia fue de 1592.90 ms, lo que representa una reducción aproximada del 22 % en la espera promedio utilizando SJF.

En cuanto a la espera máxima, FIFO registró 15026 ms y SJF 14850 ms, por lo que también se presentó una ligera mejora con SJF.

El pedido más perjudicado fue diferente en cada política: el pedido 50 en FIFO y el pedido 41 en SJF.

Los resultados muestran que SJF puede reducir el tiempo de espera promedio al favorecer los pedidos de menor duración. Sin embargo, los pedidos más grandes pueden permanecer esperando durante más tiempo.

**Conclusión:**

La implementación permitió comprobar en la práctica las diferencias entre las políticas FIFO y SJF.

FIFO conserva el orden de llegada, mientras que SJF favorece los trabajos de menor duración. En la prueba de 50 pedidos, SJF obtuvo un mejor tiempo de espera promedio.

También se comprobó el funcionamiento de dos trabajadores concurrentes y de los mecanismos de sincronización utilizados para administrar la cola.

Por último, se observó que una política de planificación puede mejorar determinados indicadores de rendimiento, pero no necesariamente beneficia por igual a todos los pedidos.

**Archivos de evidencia:**

- `src/PlanificadorPedidos.java`
- `src/ServidorPedidos.java`
- `evidencias/carga50.txt`
- `evidencias/fifo50.txt`
- `evidencias/sjf50.txt`
- `evidencias/planificacion.txt`

# Semana 11 — Administración de memoria (Unidad 3)

## Bloque 1: Memoria virtual, memoria real y páginas

### 1. Información general del sistema

Para conocer las características de memoria del equipo ejecuté los comandos `getconf PAGESIZE` y `free -h`.

- Tamaño de página: 4096 bytes (4 KB).
- Memoria RAM total: 13 GiB.
- Memoria utilizada al inicio: 2.9 GiB.
- Memoria disponible al inicio: 10 GiB.

### 2. Medición de memoria del servidor DanyNetwork

Se ejecutó el servidor Java utilizando la política FIFO y una carga de 50 pedidos. Mientras el proceso estaba activo se consultó la información disponible en `/proc/PID/status` y mediante el comando `ps`.

| Métrica | Resultado |
|---|---:|
| PID | 24683 |
| VmSize | 5,820,384 kB |
| VmRSS | 29,964 kB |
| VmData | 320,688 kB |
| VmStk | 132 kB |
| Threads | 8 |
| Fallos menores (min_flt) | 4,622 |
| Fallos mayores (maj_flt) | 0 |

Durante la medición, el sistema registró 3.0 GiB de memoria utilizada y 10 GiB disponibles.

### 3. Diferencia entre memoria virtual y memoria real

El valor de VmSize representa el espacio de memoria virtual que tiene reservado o asignado el proceso. En cambio, VmRSS representa la memoria física que realmente se encuentra residente en RAM.

En nuestro experimento, el servidor presentó 5,820,384 kB de memoria virtual y solamente 29,964 kB de memoria residente.

La relación entre ambos valores es:

5,820,384 / 29,964 = 194.25

Esto significa que el espacio virtual reportado fue aproximadamente 194.25 veces mayor que la memoria residente.

Esta diferencia es normal en Java porque la máquina virtual reserva espacio de direcciones para diferentes áreas de memoria, aunque no todas tengan que estar ocupadas físicamente al mismo tiempo.

### 4. Fallos de página

Durante la ejecución se registraron:

- 4,622 fallos menores (min_flt).
- 0 fallos mayores (maj_flt).

Los fallos menores ocurren cuando una página puede resolverse sin necesitar una lectura desde el almacenamiento. Los fallos mayores requieren una operación de entrada/salida para obtener la página.

En esta medición no se registraron fallos mayores, por lo que no observamos ese tipo de acceso durante la captura.

### 5. Identificación de las zonas de memoria

| Elemento del programa | Zona de memoria | Explicación |
|---|---|---|
| HashMap del catálogo | Heap | Almacena objetos creados dinámicamente durante la ejecución. |
| Variable local cantidad dentro de vender | Stack | Es una variable local asociada a la ejecución del método. |
| Constante con el nombre del negocio | Área de datos/constantes | Representa un dato constante del programa. En Java, su ubicación interna depende de cómo se declare y compile. |
| Pila del trabajador que atiende el pedido 7 | Stack | Cada hilo de ejecución dispone de su propia pila. |

### 6. Evidencia del experimento

Se guardaron los resultados de la medición en:

- `evidencias/memoria.txt`: información de memoria del proceso y del sistema.
- `evidencias/memoria_servidor.txt`: registro de ejecución del servidor con los 50 pedidos.

### 7. Conclusión

Con esta práctica comprendí que la memoria virtual y la memoria física no representan lo mismo. El proceso Java reportó un espacio virtual considerablemente mayor que la memoria RAM residente que utilizaba durante la medición.

También pude identificar la importancia del heap para almacenar objetos, del stack para administrar las llamadas a métodos y las variables locales, y de las páginas que utiliza el sistema operativo para administrar la memoria.

La medición permitió observar el comportamiento real del servidor DanyNetwork mientras procesaba pedidos concurrentemente mediante dos trabajadores.

## Bloque 2. El catálogo en memoria

### 1. Objetivo

Optimizar la administración del inventario mediante un HashMap que permita cargar los productos una sola vez al iniciar el sistema, evitando consultar repetidamente el archivo de catálogo.

### 2. Implementación

Se creó la clase Producto.java con los siguientes atributos:
- ID del producto.
- Nombre.
- Precio.
- Existencia.

Se modificó GestorInventario.java para utilizar:

Map<String, Producto> catalogo = new HashMap<>();

El método cargarDesde() lee el archivo de catálogo y almacena cada producto en memoria. También se incorporaron métodos para consultar precios y existencias, así como para realizar ventas manteniendo la sincronización entre hilos.

Se conservó el funcionamiento de las ventas confirmadas y rechazadas.

### 3. Prueba de funcionamiento

Se ejecutó el servidor con la carga de 50 pedidos utilizada anteriormente.

Resultados:
- Pedidos procesados: 50.
- Ventas confirmadas: 23.
- Ventas rechazadas: 27.
- Descuadres de inventario: 0.

La prueba terminó correctamente y sin errores de ejecución.

### 4. Comparación de catálogos

| Indicador | Catálogo pequeño | Catálogo grande |
|---|---:|---:|
| Productos | 8 | 50,000 |
| Archivo | catalogo.txt | catalogo_grande.txt |
| Tamaño del archivo |  — | 1.4 MB |
| Tiempo de carga | 8.452 ms | 165.614 ms |
| VmRSS | 54,116 kB | 82,220 kB |

### 5. Análisis del consumo de memoria

El incremento observado de memoria residente fue:

82,220 - 54,116 = 28,104 kB.

Costo aproximado por producto:

28,104 kB / 50,000 = 0.56208 kB por producto.

Esto equivale aproximadamente a 575 bytes por producto.

El archivo de texto ocupa aproximadamente 1.4 MB, mientras que la representación de los productos en memoria requiere espacio adicional debido a los objetos Producto, las cadenas de texto, las referencias y las estructuras internas del HashMap.

### 6. Estimación de capacidad

Tomando como referencia un presupuesto teórico de 2 GB para el catálogo:

2,000,000 kB / 0.56208 kB = aproximadamente 3.56 millones de productos.

Esta estimación es orientativa. El consumo real depende de la JVM, los nombres, los datos almacenados y el resto de la aplicación.

### 7. Memoria general del sistema

Durante la prueba con el catálogo grande se observó:

- RAM total: 13 GiB.
- RAM utilizada: 3.3 GiB.
- RAM libre: 8.5 GiB.
- RAM disponible: 10 GiB.
- Swap utilizada: 0 B.

### 8. Evidencias

Se conservaron las mediciones en:

- evidencias/memoria.txt
- evidencias/memoria_servidor.txt

El catálogo grande se generó en datos/catalogo_grande.txt con 50,000 registros.

Comando para regenerarlo:

for i in $(seq 1 50000); do
    echo "$i;producto$i;$((RANDOM % 500 + 10)).50;$((RANDOM % 100))"
done > datos/catalogo_grande.txt

Este archivo es únicamente de prueba y no debe subirse al repositorio.

### 9. Conclusión

La implementación del catálogo en memoria permite consultar y actualizar las existencias directamente mediante un HashMap, evitando realizar lecturas repetidas del archivo durante las operaciones de venta.

La prueba con 50,000 productos demostró que el catálogo puede cargarse en aproximadamente 165.614 ms. El consumo adicional de memoria fue de aproximadamente 28 MB respecto a la prueba con ocho productos.

La solución mejora el acceso al inventario y permite administrar una cantidad considerable de productos sin necesidad de consultar continuamente el archivo de texto.
