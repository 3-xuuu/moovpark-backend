import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

public class FixImports {
    public static void main(String[] args) throws IOException {
        Path startDir = Paths.get("d:/src_moovpark/be/moovpark-backend/src/main/java/com/moovpark/moovparkbackend/services");
        try (Stream<Path> stream = Files.walk(startDir)) {
            stream.filter(Files::isRegularFile)
                  .filter(p -> p.toString().endsWith(".java"))
                  .forEach(FixImports::processFile);
        }
        System.out.println("Done processing imports!");
    }

    private static void processFile(Path filePath) {
        try {
            String content = new String(Files.readAllBytes(filePath));
            if (!content.contains("import com.moovpark.moovparkbackend.services.*;")) {
                content = content.replaceFirst("package com.moovpark.moovparkbackend.services.impl;",
                        "package com.moovpark.moovparkbackend.services.impl;\n\nimport com.moovpark.moovparkbackend.services.*;\nimport com.moovpark.moovparkbackend.dto.*;");
                content = content.replaceFirst("package com.moovpark.moovparkbackend.services;",
                        "package com.moovpark.moovparkbackend.services;\n\nimport com.moovpark.moovparkbackend.services.*;\nimport com.moovpark.moovparkbackend.dto.*;");
                Files.write(filePath, content.getBytes());
                System.out.println("Fixed: " + filePath);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
