package nexo.cli;

import com.google.gson.GsonBuilder;
import nexo.core.config.ConfigParser;
import nexo.core.usage.UsageAnalyzer;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;

final class UnusedCommand {
    void run(Path path, PrintStream out) throws IOException {
        var report = UsageAnalyzer.analyze(ConfigParser.parseFile(path));
        out.println(new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create().toJson(report));
    }
}
