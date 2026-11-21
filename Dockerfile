# ════════════════════════════════════════════════════════════
# BUILD STAGE
# ════════════════════════════════════════════════════════════
FROM gradle:jdk21-corretto AS build
WORKDIR /app

# WHY split COPY thanh 2 buoc:
#   - Copy build.gradle + settings.gradle truoc, chay 'dependencies' task ->
#     Docker cache layer Gradle dependencies. Lan build sau, neu KHONG doi
#     build.gradle, Docker reuse layer nay -> tiet kiem ~60-80% build time.
#   - Neu copy ca src/ ngay tu dau, moi thay doi code se invalidate cache
#     dependencies -> moi build phai re-download. 
COPY build.gradle settings.gradle gradlew ./
COPY gradle ./gradle
RUN chmod +x gradlew
RUN ./gradlew dependencies --no-daemon || true

# Bay gio moi copy source code (layer thay doi nhanh nhat).
COPY src ./src

RUN ./gradlew build --no-daemon -x test

# ════════════════════════════════════════════════════════════
# RUN STAGE
# ════════════════════════════════════════════════════════════
# WHY 21-jre-jammy (khong phai 21-jdk):
#   - JRE ~150MB vs JDK ~500MB. Image nho hon -> pull deploy nhanh hon.
#   - Production khong can javac/jshell/jdeps.
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# WHY curl: dung cho healthcheck dinh nghia ben duoi (vs alpine "wget").
# Cleanup apt cache ngay sau khi install -> giam image size.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# WHY tao user non-root:
#   - Mac dinh container chay nhu root -> rui ro bao mat khi co lo hong RCE.
#   - 'appuser' UID 1000 = chu so huu file app.jar, khong co quyen sudo trong container.
RUN useradd -r -u 1000 -g root appuser

# WHY tao san /app/logs cho appuser:
#   - logback-spring.xml (TC-I-09) ghi log ra file trong LOG_DIR (mac dinh "logs" = /app/logs).
#   - /app thuoc root nen appuser khong tu tao duoc thu muc -> Logback loi, app khong khoi dong.
#   - Compose mount named volume vao day; volume moi se thua ownership cua thu muc nay.
RUN mkdir -p /app/logs && chown appuser:root /app/logs

COPY --from=build --chown=appuser:root /app/build/libs/*SNAPSHOT.jar app.jar

USER appuser

EXPOSE 8080

# WHY healthcheck o tang Dockerfile:
#   - 'docker ps' hien thi healthy/unhealthy column -> debug nhanh bang mat.
#   - Compose dung cho 'depends_on: condition: service_healthy' (neu service khac
#     phu thuoc backend trong tuong lai).
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

# WHY JVM flags trong ENTRYPOINT:
#   - Day la fallback. JAVA_TOOL_OPTIONS trong compose se override khi co set.
#   - UseContainerSupport: JVM doc mem_limit cgroup -> tinh heap dung muc.
#   - MaxRAMPercentage=70: dung 70% RAM container cho heap (mac dinh 25% qua it
#     voi container nho 500m -> heap chi 125m, OOM ngay khi peak).
ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=70", \
    "-XX:+ExitOnOutOfMemoryError", \
    "-XX:+UseG1GC", \
    "-jar", "app.jar"]
