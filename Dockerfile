# ==========================================
# STAGE 1: BUILD (Tầng biên dịch code)
# ==========================================
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

# 1. Tối ưu Docker Layer Caching (Cực kỳ quan trọng)
# Chỉ copy các file cấu hình Gradle vào trước để tải dependency.
# Nếu source code thay đổi nhưng file build.gradle không đổi, Docker sẽ lấy cache từ bước này -> Build cực nhanh.
COPY gradlew .
COPY gradle gradle
COPY build.gradle settings.gradle ./

# Cấp quyền thực thi cho Gradle wrapper
RUN chmod +x ./gradlew

# Tải dependencies (chỉ chạy lại khi build.gradle thay đổi)
RUN ./gradlew dependencies --no-daemon

# 2. Copy toàn bộ Source Code và tiến hành Build JAR
COPY src src
RUN ./gradlew bootJar --no-daemon -x test

# ==========================================
# STAGE 2: RUNTIME (Tầng chạy ứng dụng)
# ==========================================
# Tại sao dùng JRE thay vì JDK? Vì ứng dụng chỉ cần môi trường chạy, không cần công cụ build.
# Giảm size file từ ~800MB xuống còn ~150MB.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# 3. FIX LỖI ẨN CỦA ZXING (KIẾN TRÚC SƯ LƯU Ý BẮT BUỘC)
# Bản chất Alpine Linux rất nhẹ nên bị cắt giảm toàn bộ thư viện đồ họa (AWT/Swing).
# ZXing khi generate/đọc QR Code cần thư viện render font chữ.
# Nếu không cài dòng này, khi gọi API tạo QR, Spring Boot sẽ văng lỗi java.lang.UnsatisfiedLinkError hoặc NullPointerException và crash ngay lập tức.
RUN apk add --no-cache fontconfig ttf-dejavu

# 4. Bảo mật: Chạy ứng dụng dưới quyền Non-root User
# Tuyệt đối không chạy container bằng quyền root để tránh bị leo thang đặc quyền nếu bị hack.
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# Copy file JAR đã được build từ Stage 1 sang Stage 2
COPY --from=builder /app/build/libs/*SNAPSHOT.jar app.jar

# Mở port (Tùy chọn, Railway tự đè Port, nhưng khai báo để document)
EXPOSE 8080

# 5. Khởi động ứng dụng với các tham số tối ưu JVM cho Cloud/Docker
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]