CREATE TABLE category (
    id INTEGER PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    sort_order INTEGER NOT NULL
);

CREATE TABLE film (
    id INTEGER PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    price DECIMAL(8,2),
    category_id INTEGER NOT NULL,
    release_year INTEGER,
    director VARCHAR(255),
    cast_members VARCHAR(500),
    poster VARCHAR(255),
    CONSTRAINT film_category_fk FOREIGN KEY (category_id) REFERENCES category(id)
);

CREATE INDEX film_category_idx ON film(category_id, id);

CREATE TABLE account (
    email VARCHAR(254) PRIMARY KEY,
    display_name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL
);
