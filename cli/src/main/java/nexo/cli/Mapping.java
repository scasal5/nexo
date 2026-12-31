package nexo.cli;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Shared wire format for existing Hito 2 maps and future builds. */
record Mapping(int schemaVersion, int targetRelease, String inputSha256,
               String jarSha256, List<Change> entries) {
    record Change(String owner, String name, String descriptor, String renamed) {}

    static Mapping read(Path path) throws IOException {
        var gson = new GsonBuilder().setStrictness(Strictness.STRICT).create();
        try (var reader = Files.newBufferedReader(path)) {
            var map = gson.fromJson(reader, Mapping.class);
            if (map == null || map.schemaVersion != 1 || map.entries == null
                    || (map.targetRelease != 17 && map.targetRelease != 21)
                    || !hash(map.inputSha256) || !hash(map.jarSha256)) {
                throw new IOException("Mapa inválido o versión incompatible: " + path);
            }
            for (var entry : map.entries) {
                if (entry == null || !symbol(entry.owner) || !symbol(entry.name)
                        || !symbol(entry.renamed) || !symbol(entry.descriptor)) {
                    throw new IOException("Entrada de mapping inválida: " + path);
                }
            }
            return map;
        } catch (JsonParseException ex) {
            throw new IOException("JSON de mapping inválido: " + path, ex);
        }
    }

    private static boolean symbol(String value) {
        return value != null && !value.isBlank() && value.chars().noneMatch(Character::isISOControl);
    }

    private static boolean hash(String value) {
        return value != null && value.matches("[a-fA-F0-9]{64}");
    }

    static String digest(Path path) throws IOException {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            try (var in = new DigestInputStream(Files.newInputStream(path), digest)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
