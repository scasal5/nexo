package nexo.cli;

import nexo.core.config.ConfigException;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** CLI de inspección, transformación y diagnóstico. */
public final class Main {

    public static final int EXIT_OK = 0;
    public static final int EXIT_CONFIG_ERROR = 1;
    public static final int EXIT_UNEXPECTED_ERROR = 3;

    private Main() {
    }

    public static void main(String[] args) {
        // Preserve Unicode identifiers even when Windows redirects to a legacy code page.
        var out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        var err = new PrintStream(System.err, true, StandardCharsets.UTF_8);
        int exit = run(args, out, err);
        out.flush();
        err.flush();
        System.exit(exit);
    }

    static int run(String[] args, java.io.PrintStream out, java.io.PrintStream err) {
        if (args.length == 0) {
            err.println("Uso: nexo <inspect|unused|build> --config <archivo>");
            err.println(RetraceCommand.USAGE);
            err.println(PreviewCommand.USAGE);
            return EXIT_CONFIG_ERROR;
        }
        try {
            switch (args[0]) {
                case "inspect", "unused", "build" -> {
                    if (args.length != 3 || !args[1].equals("--config") || args[2].isBlank()) {
                        err.println("Uso: nexo " + args[0] + " --config <archivo>");
                        return EXIT_CONFIG_ERROR;
                    }
                    Path configPath = Path.of(args[2]);
                    if (args[0].equals("build")) new BuildCommand().run(configPath, out);
                    else if (args[0].equals("unused")) new UnusedCommand().run(configPath, out);
                    else new InspectCommand().run(configPath, out);
                }
                case "preview" -> new PreviewCommand().run(args, out);
                case "retrace" -> new RetraceCommand().run(args, out, err);
                default -> {
                    err.println("Comando desconocido: " + args[0]);
                    return EXIT_CONFIG_ERROR;
                }
            }
            return EXIT_OK;
        } catch (ConfigException | java.io.IOException | java.nio.file.InvalidPathException e) {
            err.println("Error de configuración o entrada: " + e.getMessage());
            return EXIT_CONFIG_ERROR;
        } catch (Exception e) {
            err.println("Error inesperado: " + e.getMessage());
            return EXIT_UNEXPECTED_ERROR;
        }
    }
}
