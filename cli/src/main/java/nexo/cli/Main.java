package nexo.cli;

import nexo.core.config.ConfigException;

import java.nio.file.Path;

/** CLI de inspección y transformación. */
public final class Main {

    public static final int EXIT_OK = 0;
    public static final int EXIT_CONFIG_ERROR = 1;
    public static final int EXIT_NOT_IMPLEMENTED = 2;
    public static final int EXIT_UNEXPECTED_ERROR = 3;

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, java.io.PrintStream out, java.io.PrintStream err) {
        if (args.length == 0) {
            err.println("Uso: nexo <inspect|build|retrace> --config <archivo>");
            return EXIT_CONFIG_ERROR;
        }

        String command = args[0];
        Path configPath = findConfigArg(args);

        return switch (command) {
            case "inspect", "build" -> execute(command, configPath, out, err);
            case "retrace" -> notImplementedYet("retrace", err);
            default -> {
                err.println("Comando desconocido: '" + command + "'. Comandos válidos: inspect, build, retrace");
                yield EXIT_CONFIG_ERROR;
            }
        };
    }

    private static int execute(String command, Path configPath, java.io.PrintStream out, java.io.PrintStream err) {
        if (configPath == null) {
            err.println("Falta --config <archivo> para " + command);
            return EXIT_CONFIG_ERROR;
        }
        try {
            if (command.equals("build")) new BuildCommand().run(configPath, out);
            else new InspectCommand().run(configPath, out);
            return EXIT_OK;
        } catch (ConfigException | java.io.IOException e) {
            err.println("Error de configuración o entrada: " + e.getMessage());
            return EXIT_CONFIG_ERROR;
        } catch (Exception e) {
            err.println("Error inesperado: " + e.getMessage());
            return EXIT_UNEXPECTED_ERROR;
        }
    }

    private static int notImplementedYet(String command, java.io.PrintStream err) {
        err.println("'" + command + "' no está implementado todavía: ver el hito 3"
                + " en ROADMAP.md.");
        return EXIT_NOT_IMPLEMENTED;
    }

    private static Path findConfigArg(String[] args) {
        for (int i = 1; i < args.length - 1; i++) {
            if ("--config".equals(args[i])) {
                return Path.of(args[i + 1]);
            }
        }
        return null;
    }
}
