# 🚀 Moovpark Multi-Tenant Platform (Backend)

Moovpark là một nền tảng SaaS (Software as a Service) quản lý trung tâm giáo dục đa tiền thuê (multi-tenant). Nền tảng Spring Boot Backend đóng vai trò như trái tim của toàn bộ hệ thống, xử lý business logic cốt lõi, Authentication/Authorization, tương tác cơ sở dữ liệu (PostgreSQL) và phục vụ các Front-end app thông qua các RESTful API chuẩn mực.

Đây là phiên bản backend kiến trúc hiện đại (Java 21/Spring Boot 3.x), được chuyển đổi và tái thiết kế (refactor) từ hệ thống .NET 8.0 sang nền tảng an toàn, dễ bảo trì và mở rộng hơn.  

## 🛠 Tech Stack

Hệ thống được xây dựng trên những công nghệ và tiêu chuẩn mới nhất của hệ sinh thái Java:

- **Framework:** [Spring Boot 3.4.x](https://spring.io/projects/spring-boot)
- **Language:** [Java 21](https://jdk.java.net/21/) (Ứng dụng mạnh mẽ các tính năng mới như Data Records, Pattern Matching, Text Blocks)
- **Data Access & ORM:** Spring Data JPA, Hibernate, JDBC 
- **Database:** PostgreSQL 16 (`org.postgresql:postgresql`)
- **Security:** Spring Security, OAuth2 Resource Server & JSON Web Token (`io.jsonwebtoken`)
- **API Documentation:** [SpringDoc OpenAPI 2.x](https://springdoc.org/) (Swagger UI)
- **Build Tool:** Gradle
- **Utilities:** Lombok (Boilerplate code reduction), ZXing (Barcode/QR Code processing)

## 🏗 System Architecture & Standards

Dự án áp dụng kiến trúc chuẩn mực **Clean Architecture** và tư duy **Clean Code**:

- **N-Tier Architecture:** Phân tách rõ ràng các layer: `Controller` $\rightarrow$ `Service` $\rightarrow$ `Repository`. Tuyệt đối không rò rỉ (leak) DB Entity ra ngoài Controller, mọi dữ liệu Response/Request giữa server và client đều phải thông qua Data Transfer Objects (DTOs).
- **RESTful API Standards:** Các endpoints tuân thủ nguyên lý thiết kế API RESTful (Sử dụng đúng HTTP methods, quy tắc đặt tên URL plural/kebab-case).
- **Error Handling:** Quản lý xử lý lỗi tập trung thông qua `@RestControllerAdvice` và `@ExceptionHandler`. Hệ thống trả về cấu trúc lỗi chuẩn chung, không throw raw Exception Stack Trace ra ngoài để đảm bảo Security.
- **Data Querying:** Tối ưu hóa hiệu năng bằng các chiến lược khắc phục lỗi N+1 query (Sử dụng `@EntityGraph` hoặc `JOIN FETCH`).

## 📂 Project Structure

```text
src/
└── main/java/com/moovpark/moovparkbackend/
    ├── config/         # System configurations (CORS, Security filter chains, v.v...)
    ├── controllers/    # API endpoints (Presentation Layer)
    ├── dto/            # Data Transfer Objects (Dùng Java Record để đảm bảo Immutable Data)
    ├── exceptions/     # Centralized Exception Handling & Custom Error classes
    ├── models/         # Database Entities (JPA @Entity, thiết lập relationships)
    ├── repositories/   # Data Access Layer (Spring Data JPA interfaces & JPQL queries)
    ├── security/       # JWT Authentication, Middleware filters, Role enforcement
    ├── services/       # Core Business Logic Layer (Interfaces và Implementations)
    └── utils/          # Utilities (ZXing QR code generator, DateFormatter, Helpers)
```

## 🔒 Phân cấp quyền hệ thống Moovpark

Hệ thống tích hợp chặt chẽ cơ chế phân quyền Role-Based Access Control (RBAC), mapping hoàn toàn với cơ chế Frontend:

1. **SYSTEM_ADMIN:** Có quyền tối cao (MoovPark Admin), giúp quản lý các chuỗi trung tâm.
2. **CENTER:** Quản lý chuỗi trung tâm tổng (Mô hình chuỗi gồm các trung tâm nhỏ/Partner).
3. **PARTNER:** Quản trị trung tâm đơn lẻ, bao gồm mọi tác vụ vận hành (CRUD sinh viên, khóa học, MoovPass).
4. **STAFF ROLES** (Nhân viên được Partner phân quyền theo chuyên môn):
   - `RECEPTION`: Lễ tân
   - `ACADEMIC`: Học vụ
   - `SALES`: Kinh doanh
   - `GATE_SCANNER`: Quét cổng tự động / Check-in MoovPass

---

### 📝 Appendix: .NET to Java Migration Guidelines
*(Đây là các nguyên tắc cốt lõi được định ra khi thực hiện quá trình refactor source code dự án)*

- **Domain Layer:** Chuyển đổi Entity EF Core sang JPA/Hibernate `class`, cấu hình chính xác quan hệ (`@OneToMany`, `@ManyToOne`), sử dụng `@Builder` Lombok, không dùng bừa bộn `@Data` để tránh lỗi hashCode.
- **DTO Layer:** Thiết kế mọi DTO (Request/Response) bằng tính năng cấu trúc `record` của Java 21. 
- **DB Queries:** Dịch thuần thục các truy vấn phức tạp LINQ sang JPQL hoặc Method Queries trong file Repository.
- **Dependency Injection:** Sử dụng Spring `@Service`, `@RestController` và Constructor Injection (`@RequiredArgsConstructor`) liên kết mềm giữa các service interface.
