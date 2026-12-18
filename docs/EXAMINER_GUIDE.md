# VyaparLux – External Examiner Guide

## 1. Project overview
VyaparLux is a single web-based billing and business-management application for small businesses. It combines dashboard, customers, products, inventory, GST invoices, payments, analytics, PDF invoices, UPI QR and WhatsApp sharing in one interface.

## 2. Technology stack
- Frontend: HTML5, CSS3, JavaScript, Chart.js
- Backend: Java 17, Jakarta Servlets and JSP
- Database access: JDBC and MySQL Connector/J
- Database: MySQL 8.0
- Server: Apache Tomcat 11
- Supporting libraries: Gson, jBCrypt, OpenPDF and ZXing

No Spring Boot, Maven or Gradle is required.

## 3. Architecture
1. Presentation: JSP, HTML, CSS and JavaScript in `WebContent/`.
2. Controller: `servlet/` receives HTTP requests and returns JSON/PDF/CSV.
3. Business logic: `service/` validates and coordinates operations.
4. Data access: `dao/` uses JDBC and PreparedStatement.
5. Database: MySQL tables in `database/vyaparlux.sql`.

The browser never connects directly to MySQL. It calls the Java Servlet API.

## 4. Important source files
- `src/main/java/com/vyaparlux/util/DBConnection.java`: central JDBC connection configuration.
- `src/main/java/com/vyaparlux/servlet/ApiServlet.java`: registration, login, customers, products, invoices, payments, inventory, settings and analytics API.
- `src/main/java/com/vyaparlux/filter/AuthFilter.java`: session and CSRF protection.
- `src/main/java/com/vyaparlux/servlet/InvoicePdfServlet.java`: PDF invoice generation.
- `src/main/java/com/vyaparlux/servlet/PaymentQrServlet.java`: UPI QR generation.
- `WebContent/js/app.js`: unified workspace UI and API requests.
- `WebContent/js/whatsapp-template.js`: editable WhatsApp message template.

## 5. Database setup and verification
Back up any existing database before applying schema changes. Do not drop a database containing real records.

```sql
USE vyaparlux_db;
SHOW TABLES;
SELECT COUNT(*) AS users_count FROM users;
SELECT COUNT(*) AS customers_count FROM customers;
SELECT COUNT(*) AS products_count FROM products;
SELECT COUNT(*) AS invoices_count FROM invoices;
SELECT COUNT(*) AS payments_count FROM payments;
SELECT COUNT(*) AS inventory_movements FROM inventory_transactions;
SELECT * FROM invoice_month_sequences;
```

Inventory reconciliation:

```sql
SELECT p.id, p.name, p.available_stock,
       COALESCE(SUM(CASE
         WHEN it.type IN ('OPENING','STOCK_IN') THEN it.quantity
         WHEN it.type IN ('SALE','STOCK_OUT') THEN -it.quantity
         WHEN it.type='ADJUSTMENT' THEN it.quantity
         ELSE 0 END),0) AS calculated_stock
FROM products p
LEFT JOIN inventory_transactions it ON it.product_id=p.id
GROUP BY p.id,p.name,p.available_stock;
```

Payment reconciliation:

```sql
SELECT i.invoice_number, i.grand_total, i.amount_paid,
       COALESCE(SUM(p.amount),0) AS payment_rows,
       i.grand_total-i.amount_paid AS balance
FROM invoices i
LEFT JOIN payments p ON p.invoice_id=i.id
GROUP BY i.id,i.invoice_number,i.grand_total,i.amount_paid;
```

## 6. Database connection
Set these environment variables in the PowerShell window that starts Tomcat:

```powershell
$env:VYAPARLUX_DB_URL = 'jdbc:mysql://localhost:3306/vyaparlux_db?useSSL=false&serverTimezone=Asia/Kolkata&characterEncoding=UTF-8'
$env:VYAPARLUX_DB_USER = 'root'
$env:VYAPARLUX_DB_PASSWORD = 'YOUR_MYSQL_PASSWORD'
```

Do not put database passwords in JavaScript, JSP, SQL source control or screenshots.

## 7. Invoice numbering
The application uses `invoice_month_sequences`, keyed by company and `YYYYMM` period. The sequence row is locked inside the invoice creation transaction. Invoice numbers use `INV-YYYYMM-0001` format and the unique `(company_id, invoice_number)` constraint prevents collisions.

## 8. GST calculation
The server calculates financial values with `BigDecimal`. For intra-state supplies, GST is divided into CGST and SGST. For inter-state supplies, IGST is used. Supported rates are 0%, 5%, 12%, 18% and 28%. The company and customer state codes must be configured correctly. This project does not file GST returns.

## 9. Payments and UPI QR
Payments are recorded as separate rows in `payments`; the invoice's `amount_paid` and status are reconciled in a JDBC transaction. A QR code only encodes a UPI payment request. It is not proof that a payment was completed. Confirm the actual payment before marking an invoice paid.

## 10. WhatsApp sharing
The editable template is in `WebContent/js/whatsapp-template.js`. The application substitutes customer, business, invoice, date, amount and payment placeholders before opening the saved customer's WhatsApp chat. Click-to-Chat pre-fills text but does not attach or send a PDF automatically. Download the PDF and attach it in WhatsApp, or configure the official WhatsApp Business Cloud API on the backend for genuine document delivery.

## 11. Inventory logic
Stock IN increases `products.available_stock` and writes a `STOCK_IN` row. Stock OUT decreases stock only when sufficient stock exists and writes a `STOCK_OUT` row. Invoice creation deducts sold quantities and records `SALE` movements in the same database transaction. Cancellation of eligible unpaid invoices restores stock and records the reversal. Do not delete movement history to correct stock; use an audited adjustment.

The schema includes `inventory_request_keys` as an idempotency ledger. To obtain duplicate-request protection, the stock endpoint must persist and enforce a unique request UUID for each user action. A frontend button lock alone is not a substitute for backend idempotency.

## 12. Security
- Passwords are stored as BCrypt hashes.
- SQL uses PreparedStatement.
- AuthFilter protects signed-in routes.
- State-changing authenticated requests use a session CSRF token.
- Session identifiers are renewed after authentication.
- Company ownership is checked in business queries.

For public deployment, use HTTPS, secure cookies, a restricted MySQL user and external secret configuration.

## 13. Five-minute examiner demonstration
1. (0:00–0:40) Explain the problem and show the unified dashboard.
2. (0:40–1:20) Add a customer and a product.
3. (1:20–2:20) Generate an invoice; explain GST, invoice number and stock deduction.
4. (2:20–3:00) Open the saved invoice PDF and show the UPI QR.
5. (3:00–3:40) Record a partial payment and show the outstanding balance.
6. (3:40–4:20) Show inventory history and low-stock indication.
7. (4:20–5:00) Show analytics and explain JDBC, Servlets, session security and MySQL persistence.

## 14. Viva questions
**Q: Why JDBC?**  
A: JDBC connects Java application code to MySQL and lets the project execute SQL using PreparedStatement and transactions.

**Q: Why PreparedStatement?**  
A: It parameterizes values, helps prevent SQL injection and handles typed values safely.

**Q: Why BigDecimal?**  
A: It avoids binary floating-point rounding errors in financial calculations.

**Q: What is a database transaction?**  
A: A group of database operations that commit together or roll back together if an operation fails.

**Q: Difference between CGST/SGST and IGST?**  
A: Intra-state supplies use CGST and SGST; inter-state supplies use IGST, subject to applicable GST rules.

**Q: Does generating a UPI QR confirm payment?**  
A: No. A QR only creates a payment request. Payment must be independently confirmed.

**Q: Does WhatsApp Click-to-Chat attach the PDF?**  
A: No. It opens a chat with pre-filled text. The PDF must be attached manually, unless a configured official Business API document workflow is used.

## 15. Known integration boundaries
WhatsApp Cloud API document sending requires Meta business credentials and webhook/configuration. Email-based password reset requires an SMTP provider. Do not present these as active unless they are configured and tested. The device share sheet depends on browser/device support.
