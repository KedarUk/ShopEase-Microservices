\set ON_ERROR_STOP on
\prompt 'User database password (local only): ' user_password
\prompt 'Product database password (local only): ' product_password
\prompt 'Order database password (local only): ' order_password
\prompt 'Payment database password (local only): ' payment_password

CREATE ROLE shopease_user LOGIN PASSWORD :'user_password';
CREATE ROLE shopease_product LOGIN PASSWORD :'product_password';
CREATE ROLE shopease_order LOGIN PASSWORD :'order_password';
CREATE ROLE shopease_payment LOGIN PASSWORD :'payment_password';

CREATE DATABASE shopease_user OWNER shopease_user;
CREATE DATABASE shopease_product OWNER shopease_product;
CREATE DATABASE shopease_order OWNER shopease_order;
CREATE DATABASE shopease_payment OWNER shopease_payment;

REVOKE CONNECT, TEMPORARY ON DATABASE shopease_user FROM PUBLIC;
REVOKE CONNECT, TEMPORARY ON DATABASE shopease_product FROM PUBLIC;
REVOKE CONNECT, TEMPORARY ON DATABASE shopease_order FROM PUBLIC;
REVOKE CONNECT, TEMPORARY ON DATABASE shopease_payment FROM PUBLIC;
