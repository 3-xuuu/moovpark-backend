import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class RefactorServices {

    public static void main(String[] args) throws IOException {
        String servicesDirPath = "d:/src_moovpark/be/moovpark-backend/src/main/java/com/moovpark/moovparkbackend/services";
        Path servicesDir = Paths.get(servicesDirPath);
        Path implDir = servicesDir.resolve("impl");

        if (!Files.exists(implDir)) {
            Files.createDirectories(implDir);
        }

        Pattern methodPattern = Pattern.compile(
                "^[ \\t]*" +
                "(?:@[\\w]+(?:\\([^)]*\\))?\\s*)*" +
                "public\\s+" +
                "(?!class|interface|enum|record)" +
                "([^\\s]+(?:<[^>]+>)?)\\s+" + // return type Group 1
                "(\\w+)\\s*" +       // method name Group 2
                "\\(" +
                "([^)]*)" +          // args Group 3
                "\\)" +
                "(\\s*throws\\s+[\\w,\\s]+)?" + // throws Group 4
                "\\s*\\{",
                Pattern.MULTILINE
        );

        Pattern importPattern = Pattern.compile("^import\\s+.*;", Pattern.MULTILINE);

        try (Stream<Path> paths = Files.list(servicesDir)) {
            paths.filter(Files::isRegularFile)
                 .filter(p -> p.toString().endsWith("Service.java"))
                 .forEach(p -> {
                     try {
                         String classContent = Files.readString(p);
                         if (classContent.contains("public interface")) return;

                         String className = p.getFileName().toString().replace(".java", "");
                         String implName = className + "Impl";

                         // 1. Rename public class to implement interface
                         String newContent = classContent.replaceAll(
                                 "\\bpublic\\s+class\\s+" + className + "\\b",
                                 "public class " + implName + " implements " + className
                         );

                         // Update Constructors
                         newContent = newContent.replaceAll(
                                 "\\b" + className + "\\s*\\(",
                                 implName + "("
                         );

                         // Replace package and add import
                         newContent = newContent.replace(
                                 "package com.moovpark.moovparkbackend.services;",
                                 "package com.moovpark.moovparkbackend.services.impl;\n\nimport com.moovpark.moovparkbackend.services." + className + ";"
                         );

                         // Find all imports
                         Matcher iMatcher = importPattern.matcher(classContent);
                         StringBuilder imports = new StringBuilder();
                         while (iMatcher.find()) {
                             imports.append(iMatcher.group()).append("\n");
                         }

                         // Extract methods
                         Matcher mMatcher = methodPattern.matcher(classContent);
                         StringBuilder interfaceMethods = new StringBuilder();
                         while (mMatcher.find()) {
                             String retType = mMatcher.group(1).trim();
                             String methodName = mMatcher.group(2).trim();
                             String argsContent = mMatcher.group(3).trim();
                             String throwsClause = mMatcher.group(4) == null ? "" : mMatcher.group(4);

                             if (methodName.equals(className)) continue;

                             interfaceMethods.append("    ").append(retType).append(" ")
                                     .append(methodName).append("(").append(argsContent).append(")").append(throwsClause).append(";\n");
                         }

                         String interfaceFileContent = String.format(
                                 "package com.moovpark.moovparkbackend.services;\n\n%s\npublic interface %s {\n%s\n}\n",
                                 imports.toString(),
                                 className,
                                 interfaceMethods.toString()
                         );

                         // Write
                         Path implPath = implDir.resolve(implName + ".java");
                         Files.writeString(implPath, newContent);
                         Files.writeString(p, interfaceFileContent);

                         System.out.println("Migrated " + className + " -> " + implName);

                     } catch (IOException e) {
                         e.printStackTrace();
                     }
                 });
        }
    }
}
