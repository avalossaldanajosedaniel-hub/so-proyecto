public class PruebaMemoria {

    static void memoria(String etiqueta) {
        Runtime rt = Runtime.getRuntime();

        long usadaMB = (rt.totalMemory() - rt.freeMemory())
                / (1024 * 1024);

        System.out.println(
            "[MEM] " + etiqueta + ": " + usadaMB + " MB en el heap"
        );
    }

    public static void main(String[] args) throws Exception {

        if (args.length != 1) {
            System.out.println("Uso: java PruebaMemoria ruta_catalogo");
            return;
        }

        System.gc();
        Thread.sleep(1000);

        memoria("ANTES DE CARGAR");

        GestorInventario inventario = new GestorInventario();
        inventario.cargarDesde(args[0]);

        System.gc();
        Thread.sleep(1000);

        memoria("DESPUES DE CARGAR");

        System.out.println("PID: " +
                ProcessHandle.current().pid());

        System.out.println("Prueba activa durante 30 segundos...");

        Thread.sleep(30000);
    }
}
