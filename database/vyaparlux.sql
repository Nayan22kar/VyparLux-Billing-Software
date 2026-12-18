CREATE DATABASE IF NOT EXISTS vyaparlux_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE vyaparlux_db;

CREATE TABLE IF NOT EXISTS roles (id TINYINT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(30) NOT NULL UNIQUE);
INSERT IGNORE INTO roles(name) VALUES ('ADMIN'),('STAFF');
CREATE TABLE IF NOT EXISTS users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, role_id TINYINT NOT NULL DEFAULT 2, full_name VARCHAR(120) NOT NULL,
 email VARCHAR(190) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 CONSTRAINT fk_user_role FOREIGN KEY(role_id) REFERENCES roles(id)
);
CREATE TABLE IF NOT EXISTS companies (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, owner_user_id BIGINT NOT NULL UNIQUE, company_name VARCHAR(160) NOT NULL DEFAULT 'VyaparLux Business', gstin VARCHAR(15), business_type VARCHAR(80),
 address TEXT, city VARCHAR(100), state VARCHAR(100), state_code VARCHAR(2), pin_code VARCHAR(10), mobile VARCHAR(20), email VARCHAR(190), website VARCHAR(190),
 upi_id VARCHAR(120), bank_details TEXT, ifsc VARCHAR(20), invoice_prefix VARCHAR(20) NOT NULL DEFAULT 'VL', next_invoice_number BIGINT NOT NULL DEFAULT 1,
 default_gst_mode ENUM('EXCLUSIVE','INCLUSIVE') NOT NULL DEFAULT 'EXCLUSIVE', payment_terms VARCHAR(255), footer TEXT, terms TEXT, logo_path VARCHAR(500), signature_path VARCHAR(500),
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(owner_user_id) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS customers (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, company_id BIGINT NOT NULL, name VARCHAR(160) NOT NULL, mobile VARCHAR(20), email VARCHAR(190), address TEXT, shipping_address TEXT,
 gstin VARCHAR(15), state VARCHAR(100), state_code VARCHAR(2), opening_balance DECIMAL(14,2) NOT NULL DEFAULT 0, active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(company_id) REFERENCES companies(id), INDEX idx_customer_name(company_id,name), INDEX idx_customer_mobile(company_id,mobile)
);
CREATE TABLE IF NOT EXISTS product_categories (id BIGINT PRIMARY KEY AUTO_INCREMENT, company_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, UNIQUE(company_id,name), FOREIGN KEY(company_id) REFERENCES companies(id));
CREATE TABLE IF NOT EXISTS products (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, company_id BIGINT NOT NULL, category_id BIGINT, name VARCHAR(160) NOT NULL, sku VARCHAR(80), barcode VARCHAR(100), hsn_sac VARCHAR(20),
 purchase_price DECIMAL(14,2) NOT NULL DEFAULT 0, selling_price DECIMAL(14,2) NOT NULL DEFAULT 0, gst_rate DECIMAL(5,2) NOT NULL DEFAULT 0,
 available_stock DECIMAL(14,3) NOT NULL DEFAULT 0, min_stock DECIMAL(14,3) NOT NULL DEFAULT 0, unit VARCHAR(30) NOT NULL DEFAULT 'pcs', description TEXT, active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(company_id) REFERENCES companies(id), FOREIGN KEY(category_id) REFERENCES product_categories(id), UNIQUE(company_id,sku), INDEX idx_product_name(company_id,name), INDEX idx_product_stock(company_id,available_stock)
);
CREATE TABLE IF NOT EXISTS invoices (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, company_id BIGINT NOT NULL, customer_id BIGINT, invoice_number VARCHAR(40) NOT NULL, invoice_date DATE NOT NULL, due_date DATE,
 invoice_type ENUM('GST','BILL_OF_SUPPLY') NOT NULL DEFAULT 'GST', status ENUM('DRAFT','GENERATED','PAID','PARTIALLY_PAID','UNPAID','OVERDUE','CANCELLED') NOT NULL DEFAULT 'DRAFT',
 place_of_supply VARCHAR(100), reference_number VARCHAR(100), payment_terms VARCHAR(255), notes TEXT, gst_mode ENUM('EXCLUSIVE','INCLUSIVE') NOT NULL DEFAULT 'EXCLUSIVE',
 subtotal DECIMAL(14,2) NOT NULL DEFAULT 0, discount_total DECIMAL(14,2) NOT NULL DEFAULT 0, taxable_total DECIMAL(14,2) NOT NULL DEFAULT 0,
 cgst_total DECIMAL(14,2) NOT NULL DEFAULT 0, sgst_total DECIMAL(14,2) NOT NULL DEFAULT 0, igst_total DECIMAL(14,2) NOT NULL DEFAULT 0,
 other_charges DECIMAL(14,2) NOT NULL DEFAULT 0, round_off DECIMAL(14,2) NOT NULL DEFAULT 0, grand_total DECIMAL(14,2) NOT NULL DEFAULT 0,
 amount_paid DECIMAL(14,2) NOT NULL DEFAULT 0, created_by BIGINT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 FOREIGN KEY(company_id) REFERENCES companies(id), FOREIGN KEY(customer_id) REFERENCES customers(id), FOREIGN KEY(created_by) REFERENCES users(id), UNIQUE(company_id,invoice_number), INDEX idx_invoice_date(company_id,invoice_date), INDEX idx_invoice_status(company_id,status)
);
CREATE TABLE IF NOT EXISTS invoice_items (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, invoice_id BIGINT NOT NULL, product_id BIGINT, product_name VARCHAR(160) NOT NULL, product_code VARCHAR(80), hsn_sac VARCHAR(20),
 quantity DECIMAL(14,3) NOT NULL, unit VARCHAR(30), rate DECIMAL(14,2) NOT NULL, discount DECIMAL(14,2) NOT NULL DEFAULT 0, gst_rate DECIMAL(5,2) NOT NULL DEFAULT 0,
 taxable_amount DECIMAL(14,2) NOT NULL, cgst DECIMAL(14,2) NOT NULL DEFAULT 0, sgst DECIMAL(14,2) NOT NULL DEFAULT 0, igst DECIMAL(14,2) NOT NULL DEFAULT 0, line_total DECIMAL(14,2) NOT NULL,
 FOREIGN KEY(invoice_id) REFERENCES invoices(id), FOREIGN KEY(product_id) REFERENCES products(id), INDEX idx_invoice_item(invoice_id)
);
CREATE TABLE IF NOT EXISTS payments (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, invoice_id BIGINT NOT NULL, amount DECIMAL(14,2) NOT NULL, method ENUM('CASH','UPI','BANK_TRANSFER','CARD','CHEQUE','OTHER') NOT NULL,
 transaction_id VARCHAR(120), paid_at DATETIME NOT NULL, notes VARCHAR(500), recorded_by BIGINT NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(invoice_id) REFERENCES invoices(id), FOREIGN KEY(recorded_by) REFERENCES users(id), INDEX idx_payment_date(paid_at), INDEX idx_payment_invoice(invoice_id)
);
CREATE TABLE IF NOT EXISTS inventory_transactions (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, product_id BIGINT NOT NULL, invoice_id BIGINT, user_id BIGINT NOT NULL, type ENUM('OPENING','STOCK_IN','STOCK_OUT','SALE','ADJUSTMENT') NOT NULL,
 quantity DECIMAL(14,3) NOT NULL, unit_cost DECIMAL(14,2) NOT NULL DEFAULT 0, note VARCHAR(500), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(product_id) REFERENCES products(id), FOREIGN KEY(invoice_id) REFERENCES invoices(id), FOREIGN KEY(user_id) REFERENCES users(id), INDEX idx_inventory_product(product_id,created_at)
);
CREATE TABLE IF NOT EXISTS activity_logs (id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT, company_id BIGINT, action VARCHAR(80) NOT NULL, entity_type VARCHAR(80), entity_id BIGINT, detail VARCHAR(500), ip_address VARCHAR(45), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(user_id) REFERENCES users(id), INDEX idx_activity_company(company_id,created_at));
CREATE TABLE IF NOT EXISTS login_history (id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT, email VARCHAR(190) NOT NULL, success BOOLEAN NOT NULL, ip_address VARCHAR(45), user_agent VARCHAR(500), attempted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(user_id) REFERENCES users(id), INDEX idx_login_email(email,attempted_at));
-- Monthly sequence rows are locked inside the invoice-creation transaction.
CREATE TABLE IF NOT EXISTS invoice_month_sequences (company_id BIGINT NOT NULL, period CHAR(6) NOT NULL, next_number BIGINT NOT NULL DEFAULT 1, PRIMARY KEY(company_id,period), FOREIGN KEY(company_id) REFERENCES companies(id));
CREATE TABLE IF NOT EXISTS payment_status_changes (id BIGINT PRIMARY KEY AUTO_INCREMENT, invoice_id BIGINT NOT NULL, user_id BIGINT NOT NULL, old_status VARCHAR(30) NOT NULL, new_status VARCHAR(30) NOT NULL, old_amount_paid DECIMAL(14,2) NOT NULL, new_amount_paid DECIMAL(14,2) NOT NULL, note VARCHAR(500), changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(invoice_id) REFERENCES invoices(id), FOREIGN KEY(user_id) REFERENCES users(id), INDEX idx_payment_status_change(invoice_id,changed_at));
CREATE TABLE IF NOT EXISTS whatsapp_logs (id BIGINT PRIMARY KEY AUTO_INCREMENT, invoice_id BIGINT NOT NULL, channel ENUM('CLICK_TO_CHAT','CLOUD_API') NOT NULL, recipient VARCHAR(30), provider_message_id VARCHAR(150), status VARCHAR(40) NOT NULL, response TEXT, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(invoice_id) REFERENCES invoices(id));

-- Create the first administrator via the registration page; role assignment is restricted to an existing administrator.


-- Idempotency ledger for Stock IN / Stock OUT submissions.
-- The Inventory API should supply a UUID request key per user action.
CREATE TABLE IF NOT EXISTS inventory_request_keys (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  company_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  request_key CHAR(36) NOT NULL,
  product_id BIGINT NOT NULL,
  movement_type ENUM('STOCK_IN','STOCK_OUT') NOT NULL,
  quantity DECIMAL(14,3) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_inventory_request UNIQUE (company_id, request_key),
  CONSTRAINT fk_inventory_request_company FOREIGN KEY (company_id) REFERENCES companies(id),
  CONSTRAINT fk_inventory_request_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_inventory_request_product FOREIGN KEY (product_id) REFERENCES products(id),
  CONSTRAINT chk_inventory_request_quantity CHECK (quantity > 0)
) ENGINE=InnoDB;
