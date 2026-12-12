# Online Banking System (Java + Spring Boot + MySQL)

A complete, responsive, full-stack **Online Banking System** suitable for a B.Tech Computer Science & Engineering final-year project.

---

## 1. Project Structure

```text
onlinebanking System/
├── database/
│   └── schema.sql                         # MySQL DDL script (5 normalized tables)
├── src/
│   ├── main/
│   │   ├── java/com/onlinebanking/
│   │   │   ├── OnlineBankingApplication.java
│   │   │   ├── config/                    # Default Admin DataInitializer
│   │   │   ├── controller/                # AuthController, CustomerController, AdminController
│   │   │   ├── dto/                       # Request/Response DTOs
│   │   │   ├── entity/                    # User, Admin, Account, Transaction, Beneficiary + Enums
│   │   │   ├── exception/                 # GlobalExceptionHandler & custom exceptions
│   │   │   ├── repository/                # Spring Data JPA repositories
│   │   │   ├── security/                  # JWT Util, Filter, UserDetailsService, SecurityConfig
│   │   │   └── service/                   # Business logic & @Transactional operations
│   │   └── resources/
│   │       ├── application.properties     # MySQL & JWT configuration
│   │       └── static/                    # Responsive HTML, CSS, JS, Bootstrap 5 frontend
│   │           ├── index.html
│   │           ├── login.html
│   │           ├── register.html
│   │           ├── dashboard.html         # Customer Banking Dashboard
│   │           ├── admin-dashboard.html   # Admin Management Console
│   │           ├── css/styles.css
│   │           └── js/
│   │               ├── api.js
│   │               ├── customer-dashboard.js
│   │               └── admin-dashboard.js
└── pom.xml
```

---

## 2. Database Setup (MySQL)

1. Ensure **MySQL Server 8.0** is running on `localhost:3306`.
2. Open MySQL Workbench or MySQL CLI and execute [`database/schema.sql`](database/schema.sql):
   ```sql
   SOURCE database/schema.sql;
   ```
   *(Spring Boot is also configured with `createDatabaseIfNotExist=true` and `spring.jpa.hibernate.ddl-auto=update`, so it will auto-create tables if needed.)*
3. Update `spring.datasource.username` and `spring.datasource.password` in `src/main/resources/application.properties` if your MySQL credentials differ from `root` / `root`.

---

## 3. Running the Spring Boot Application

### Option A: Using Maven CLI
```bash
mvn clean spring-boot:run
```

### Option B: Using IntelliJ IDEA or VS Code
1. Open the project folder (`pom.xml`) as a **Maven Project**.
2. Wait for Maven dependencies to download.
3. Run `com.onlinebanking.OnlineBankingApplication`.
4. Open your browser and visit:
   - **Homepage**: `http://localhost:8080/index.html`
   - **Customer Registration**: `http://localhost:8080/register.html`
   - **Login (Customer & Admin)**: `http://localhost:8080/login.html`

---

## 4. Default Admin Credentials

On first startup, `DataInitializer` automatically seeds an administrator in both `users` and `admins` tables:
- **Email**: `admin@onlinebank.com`
- **Password**: `Admin@123`

---

## 5. Testing All Features

1. **Customer Registration & Auto Account Number**:
   - Visit `/register.html`, create Customer A (e.g., `alice@example.com`), and note the 12-digit `1001xxxxxxxx` account number on `/dashboard.html`.
   - Register a second customer Customer B (`bob@example.com`) in an incognito window to test transfers.
2. **Deposit & Withdraw**:
   - Go to **Deposit & Withdraw** in the Customer Dashboard, deposit `₹10,000`, verify real-time balance update, then withdraw `₹2,000`.
3. **Beneficiaries & Fund Transfer**:
   - Add Customer B's account number under **Beneficiaries**.
   - Go to **Fund Transfer**, pick Customer B, transfer `₹2,500`, and verify both accounts update atomically.
4. **Transaction History & Statement Download**:
   - Open **Transactions & Statement**, filter by type/account, and click **Download CSV Statement**.
5. **Admin Module**:
   - Login as `admin@onlinebank.com` / `Admin@123`.
   - View live customer statistics, edit customer details, create an extra account, block/activate an account (verify blocked accounts cannot transact), monitor transactions, and export CSV reports.
