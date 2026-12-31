package nexo.core.plan;

import nexo.core.config.NexoConfig;
import nexo.core.index.GlobalIndex;
import nexo.core.rules.RuleSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.List;
import java.util.jar.*;
import javax.tools.ToolProvider;
import static org.junit.jupiter.api.Assertions.*;

class TargetReleaseTest {
    @Test
    void distinguishesPlatformMembersEvenWithSameClassVersion(@TempDir Path dir) throws Exception {
        Path src = dir.resolve("Client.java");
        Files.writeString(src, """
            class Client {
                private Client() {}
                Missing[] descriptorOnly;
                Object read(java.util.ArrayList<?> list) { return list.getFirst(); }
            }
            class Missing {}
            """);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "--release", "21", "-d", dir.toString(), src.toString()));
        Path jar = dir.resolve("client.jar");
        try (var out = new JarOutputStream(Files.newOutputStream(jar))) {
            out.putNextEntry(new JarEntry("Client.class"));
            byte[] bytes = Files.readAllBytes(dir.resolve("Client.class"));
            bytes[7] = 61; // simulate a Java 17 class compiled against newer APIs
            out.write(bytes);
        }
        for (int target : List.of(17, 21)) {
            var config = new NexoConfig(1, jar, dir, List.of(), target, List.of("Client"), List.of(),
                    new NexoConfig.RenameConfig(true, false), true, dir);
            var planner = new InspectionPlanner(GlobalIndex.build(jar, List.of(), target),
                    new RuleSet(config.include(), config.keep()), config);
            var plan = planner.plan("");
            assertEquals(target == 17, plan.stream().anyMatch(e -> e.reason().contains("getFirst")));
            assertTrue(plan.stream().anyMatch(e -> e.reason().contains("Missing")));
            assertFalse(plan.stream().anyMatch(e -> e.kind() == PlanEntry.Kind.RENAME));
        }
    }
}
