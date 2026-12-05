#!/bin/bash
set -e

mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" <<EOSQL

CREATE DATABASE IF NOT EXISTS ecommerce_user
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS product_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS order_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'shopsphere_user'@'%'
    IDENTIFIED BY '${USER_DB_PASSWORD}';

CREATE USER IF NOT EXISTS 'shopsphere_product'@'%'
    IDENTIFIED BY '${PRODUCT_DB_PASSWORD}';

CREATE USER IF NOT EXISTS 'shopsphere_order'@'%'
    IDENTIFIED BY '${ORDER_DB_PASSWORD}';

GRANT ALL PRIVILEGES ON ecommerce_user.* TO 'shopsphere_user'@'%';
GRANT ALL PRIVILEGES ON product_db.* TO 'shopsphere_product'@'%';
GRANT ALL PRIVILEGES ON order_db.* TO 'shopsphere_order'@'%';

FLUSH PRIVILEGES;

EOSQL