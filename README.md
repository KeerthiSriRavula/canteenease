# CanteenEase – College Canteen Pre-order and Pickup Queue Management System

CanteenEase is a full-stack Java web application built with **HTML5, CSS3, Vanilla JavaScript, Java Servlets (Jakarta EE 10 / Servlet 6.0), JDBC, and MySQL**. It reduces waiting time and overcrowding at college canteens by letting students pre-order food, receive a unique pickup token (`ORD-000101`), and track preparation status, while canteen staff manage the menu, process incoming orders in queue order, and track daily sales.

---

## 1. Tech Stack

- **Frontend:** HTML5, CSS3, Vanilla JavaScript (`fetch` API with JSON)
- **Backend:** Java 17+, Jakarta Servlets (`jakarta.servlet-api 6.0`), JDBC
- **Database:** MySQL 8+
- **Libraries:** MySQL Connector/J (`9.1.0`), Google Gson (`2.11.0`), jBCrypt (`0.4`), JUnit 5 (`5.10.2`)
- **Build & Server:** Apache Maven `3.9+`, Apache Tomcat `10.1+`

---

## 2. Layered Architecture

```
Browser (HTML/CSS/JS Fetch API)
        │  JSON over HTTP + Session Cookie (JSESSIONID)
        ▼
Filter Layer (AuthFilter) ──► Enforces session login & STUDENT / STAFF roles
        │
        ▼
Servlet Layer (com.canteenease.servlet.*) ──► Parses JSON, delegates to services, writes JSON
        │
        ▼
Service Layer (com.canteenease.service.*) ──► Business rules, validation, price calculation
        │
        ▼
DAO Layer (com.canteenease.dao.*) ──► JDBC PreparedStatements & Transactions
        │
        ▼
MySQL Database (canteenease_db)
```

### Important Java Classes

| Package | Class | Responsibility |
| :--- | :--- | :--- |
| `model` | `User`, `FoodCategory`, `FoodItem`, `Order`, `OrderItem` | POJOs mirroring database tables (`passwordHash` marked `transient` so Gson never exposes it). |
| `dao` | `UserDAO` | User lookups and student creation using `PreparedStatement` (hardcodes `STUDENT` role). |
| `dao` | `FoodCategoryDAO`, `FoodItemDAO` | Category CRUD, menu search/filtering, availability updates, and staff menu management. |
| `dao` | `OrderDAO`, `OrderItemDAO` | Atomic JDBC transaction (`setAutoCommit(false)` / `commit()` / `rollback()`) to create orders, generate `ORD-000xxx` tokens, and store snapshot `order_items`; daily aggregate SQL queries. |
| `service` | `AuthenticationService` | Validates registration/login inputs, prevents duplicate emails, hashes/verifies passwords via BCrypt. |
| `service` | `FoodItemService` | Validates category and food item fields, enforces positive prices and valid availability states. |
| `service` | `OrderService` | Authoritative cart validation, DB price lookup, total computation, ownership checks, cancellation rule (`RECEIVED` only), and strict linear staff status transitions (`RECEIVED -> PREPARING -> READY -> COLLECTED`). |
| `service` | `DashboardService` | Retrieves today's order counts, completed sales, and popular items. |
| `filter` | `AuthFilter` | Protects `/api/orders*` (STUDENT only), `/api/staff/*` (STAFF only), and `/staff/*` pages. |
| `servlet` | `AuthServlet`, `CategoryServlet`, `MenuServlet`, `StaffMenuServlet`, `OrderServlet`, `StaffOrderServlet`, `StaffDashboardServlet` | REST-style JSON HTTP handlers mapped via `@WebServlet`. |
| `util` | `DBUtil`, `PasswordUtil`, `JsonUtil`, `ValidationUtil`, `AppException` | JDBC config loader, BCrypt helper, Gson request/response envelope helpers, input validators. |

---

## 3. Database Schema & Relationships

The schema in [database/canteenease.sql](database/canteenease.sql) creates `canteenease_db` with 5 normalized tables:

1. **`users`** (`user_id` PK, `email` UNIQUE, `password_hash`, `role` ENUM `STUDENT`/`STAFF`, `account_status`)
   - One student (`users.user_id`) can place **many** orders (`orders.student_id`, 1:N).
2. **`food_categories`** (`category_id` PK, `category_name` UNIQUE)
   - One category contains **many** food items (`food_items.category_id`, 1:N, `ON DELETE RESTRICT`).
3. **`food_items`** (`item_id` PK, `category_id` FK, `price` DECIMAL(10,2), `availability_status`)
4. **`orders`** (`order_id` PK `AUTO_INCREMENT=101`, `order_code` UNIQUE e.g. `ORD-000101`, `student_id` FK, `total_amount` DECIMAL(10,2), `order_status`, `payment_method`, `payment_status`)
5. **`order_items`** (`order_item_id` PK, `order_id` FK `ON DELETE CASCADE`, `item_id` FK `ON DELETE SET NULL`, `item_name`, `quantity`, `unit_price`, `subtotal`)
   - Captures **`item_name`** and **`unit_price` at purchase time** so editing menu prices later never alters historical bills.

---

## 4. Setup & Run Instructions

### Option A: Zero-Password Quick Start (Default — Recommended)

CanteenEase is pre-configured to run **out of the box with no MySQL password required**, using an embedded **H2 database in MySQL compatibility mode** (stored persistently in `~/canteenease-data/canteenease_db`). On startup, `AppStartupListener` and `DBUtil` automatically create all 5 tables, seed the 5 food categories, 15 menu items, and the default staff account.

Double-click **`run.bat`** (or run `.\run.bat` in PowerShell):
- Builds `target/canteenease.war`
- Deploys it to `.tools/apache-tomcat-10.1.62`
- Starts Tomcat at **http://localhost:8082/canteenease/**

To stop Tomcat later, run **`stop.bat`**.

### Option B: External MySQL 8 Server Setup

When you want to connect to your external MySQL 8+ server instead:

1. Execute [database/canteenease.sql](database/canteenease.sql) in MySQL Workbench or MySQL CLI:
   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 9.1\bin\mysql.exe" -u root -p < database\canteenease.sql
   ```
2. Create `src/main/resources/db.local.properties` (already gitignored):
   ```properties
   db.url=jdbc:mysql://localhost:3306/canteenease_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
   db.username=root
   db.password=YOUR_MYSQL_PASSWORD
   ```
3. Run `.\run.bat` to rebuild and start Tomcat.

### Staff Account Setup

Public registration (`/register.html`) **only creates `STUDENT` accounts**. To provision an authorized staff account:

- **Default Development Staff Account** (seeded by `canteenease.sql`):
  - **Email:** `staff@canteenease.edu`
  - **Password:** `Staff@123`
- **To create a custom staff account securely:**
  1. Generate a BCrypt hash using `PasswordUtil`:
     ```powershell
     .\.tools\apache-maven-3.9.16\bin\mvn.cmd compile
     java -cp "target\classes;$env:USERPROFILE\.m2\repository\org\mindrot\jbcrypt\0.4\jbcrypt-0.4.jar" com.canteenease.util.PasswordUtil "YourStrongPassword"
     ```
  2. Insert the staff user in MySQL:
     ```sql
     INSERT INTO users (full_name, email, password_hash, role, account_status)
     VALUES ('Staff Name', 'newstaff@canteenease.edu', '<GENERATED_BCRYPT_HASH>', 'STAFF', 'ACTIVE');
     ```

### Step 4: Build & Run on Apache Tomcat

Portable Maven (`3.9.16`) and Apache Tomcat (`10.1.62`) are included under `.tools/` (or use your system `mvn` / Tomcat):

```powershell
# 1. Run unit tests and package WAR
.\.tools\apache-maven-3.9.16\bin\mvn.cmd clean test package

# 2. Deploy WAR to Tomcat
Copy-Item target\canteenease.war .tools\apache-tomcat-10.1.62\webapps\canteenease.war -Force

# 3. Start Tomcat
.\.tools\apache-tomcat-10.1.62\bin\startup.bat
```

Open **http://localhost:8080/canteenease/** in your browser.

---

## 5. REST API Endpoint Reference

### Authentication
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Register a new `STUDENT` account and start session |
| `POST` | `/api/auth/login` | Public | Authenticate student or staff using BCrypt |
| `POST` | `/api/auth/logout` | Public | Invalidate session and clear cookie |
| `GET` | `/api/auth/me` | Public | Check current authenticated user |

### Categories & Menu
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/categories` | Public | List all food categories |
| `GET` | `/api/menu` | Public | List `AVAILABLE` items (`?categoryId=&search=&popular=true`) |
| `GET` | `/api/menu/{id}` | Public | Get single food item details |
| `GET/POST` | `/api/staff/menu` | Staff | List all items (incl. unavailable) / Add item |
| `PUT/DELETE` | `/api/staff/menu/{id}` | Staff | Edit item or availability / Delete item |
| `GET/POST/PUT/DELETE` | `/api/staff/categories/*` | Staff | Manage food categories |

### Student Orders
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/orders` | Student | Place order from cart (`items: [{itemId, quantity}]`) |
| `GET` | `/api/orders/my-orders` | Student | List logged-in student's order history |
| `GET` | `/api/orders/{id}` | Student | View own order details and items |
| `PUT` | `/api/orders/{id}/cancel` | Student | Cancel own order (allowed only in `RECEIVED` status) |

### Staff Order Processing & Dashboard
| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/staff/orders` | Staff | List orders (`?status=RECEIVED` or `?queue=active`) |
| `GET` | `/api/staff/orders/{id}` | Staff | View order details with student info |
| `PUT` | `/api/staff/orders/{id}/status` | Staff | Advance status (`RECEIVED -> PREPARING -> READY -> COLLECTED`) |
| `GET` | `/api/staff/dashboard` | Staff | Daily order counts, completed sales, and top items |

---

## 6. Manual Testing Checklist

1. Register a student at `/register.html` -> verify redirect to `/menu.html` and navbar shows student name.
2. Log out and log back in at `/login.html`.
3. While logged in as a student, visit `/staff/dashboard.html` -> verify server redirects away (forbidden).
4. Log in as staff (`staff@canteenease.edu` / `Staff@123`) -> verify redirect to `/staff/dashboard.html`.
5. In **Menu Management**, add a new food item, edit an item's price, and toggle an item to `UNAVAILABLE`.
6. Log in as student -> verify unavailable items do not appear in `/menu.html`, search by name, and filter by category.
7. Add multiple items to cart -> increase/decrease quantities, remove an item, verify empty cart cannot proceed.
8. Proceed to `/checkout.html` -> confirm order -> verify unique token (`ORD-000101` etc.) appears on `/order-confirmation.html` with correct DB-calculated total.
9. Open `/my-orders.html` -> view order details, verify snapshot prices remain unchanged even if staff later edits menu price.
10. Test cancellation: cancel a `RECEIVED` order -> succeeds; try cancelling after staff moves it to `PREPARING` -> rejected.
11. As staff in **Incoming Orders** / **Pickup Queue**, advance an order: `RECEIVED -> PREPARING -> READY -> COLLECTED`. Verify invalid transitions are rejected by `/api/staff/orders/{id}/status`.
12. Refresh `/order-tracking.html` as student to see progress steps update.
13. Check **Dashboard & Reports** to verify daily order counts, cancelled counts, and `Total Sales Today` exclude cancelled orders.

---

## 7. Troubleshooting

- **`Access denied for user 'root'@'localhost'`**: Set your MySQL password in `src/main/resources/db.local.properties` or via `$env:CANTEENEASE_DB_PASSWORD`.
- **`Unknown database 'canteenease_db'`**: Run `database/canteenease.sql` in MySQL Workbench or MySQL CLI before starting Tomcat.
- **Port 8080 already in use**: Stop any existing Tomcat/server process or change `<Connector port="8080" ...>` in `.tools/apache-tomcat-10.1.62/conf/server.xml`.
- **401/403 on Staff Portal**: Make sure you are signed in with a `STAFF` user (`staff@canteenease.edu`) rather than a `STUDENT` account.

---

## 8. Cloud Deployment Guide (Docker + Render)

CanteenEase includes [Dockerfile](Dockerfile), [.dockerignore](.dockerignore), and [render.yaml](render.yaml) to deploy directly to **Render** (or Railway / Koyeb) as `ROOT.war` (`https://your-app.onrender.com/`).

### Step 1: Push Project to GitHub
```powershell
cd e:\keerthi_resume_projects\canteenease
git init
git add .
git commit -m "Initial commit - CanteenEase full-stack app"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/canteenease.git
git push -u origin main
```
*(Note: `.tools/` and `target/` are ignored automatically by `.gitignore`.)*

### Step 2: Deploy on Render (Free Tier)
1. Sign in at [https://render.com](https://render.com) with GitHub.
2. Click **New +** → **Web Service** → select your `canteenease` repository.
3. Render detects `Dockerfile` (or `render.yaml`) automatically:
   - **Runtime:** Docker
   - **Instance Type:** Free
4. Click **Create Web Service** and wait ~3–5 minutes for the first build.
5. Open your live URL (e.g., `https://canteenease.onrender.com/`).

### Step 3 (Optional): Persist Data Permanently with Free Cloud MySQL
On free containers, embedded H2 resets whenever the container restarts. To keep student registrations and orders permanently:
1. Create a free MySQL database on **Aiven** ([https://aiven.io](https://aiven.io)) or **Railway**.
2. In Render → **Environment Variables**, add:
   - `CANTEENEASE_DB_URL` = `jdbc:mysql://HOST:PORT/DB_NAME?sslMode=REQUIRED&serverTimezone=UTC`
   - `CANTEENEASE_DB_USER` = `<your-db-user>`
   - `CANTEENEASE_DB_PASSWORD` = `<your-db-password>`
3. Click **Save Changes** — `DBUtil` automatically creates all tables and seeds the menu & staff account on startup.

