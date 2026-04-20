# --- BƯỚC 1: BUILD STAGE ---
FROM gradle:jdk21-corretto AS build
WORKDIR /app

# Copy cấu hình Gradle và wrapper để tận dụng cache của Docker
COPY build.gradle settings.gradle gradlew ./
COPY gradle ./gradle

# Cấp quyền thực thi cho gradlew
RUN chmod +x gradlew

# Copy toàn bộ mã nguồn
COPY src ./src

# Dùng gradlew thay vì gradle để đảm bảo đúng version của dự án (bỏ qua test)
RUN ./gradlew build --no-daemon -x test

# --- BƯỚC 2: RUN STAGE ---
# Đổi sang dùng JRE 21 (Môi trường chạy) thay vì JDK (Môi trường build) để image nhẹ và bảo mật hơn
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# Copy file .jar từ build stage sang
COPY --from=build /app/build/libs/*SNAPSHOT.jar app.jar

# Mở port cho Nginx gọi vào
EXPOSE 8080

# Lệnh khởi chạy ứng dụng
ENTRYPOINT ["java", "-jar", "app.jar"]