create table member (
    id            uuid primary key,
    name          varchar(120) not null,
    email         varchar(160) not null unique,
    password_hash varchar(100) not null,
    role          varchar(20)  not null,
    entitlements  varchar(255) not null default '',
    gift_points   integer      not null default 0 check (gift_points >= 0)
);

create table category (
    id   uuid primary key,
    name varchar(80) not null,
    slug varchar(80) not null unique
);

create table brand (
    id   uuid primary key,
    name varchar(120) not null
);

create table author (
    id   uuid primary key,
    name varchar(120) not null
);

create table product (
    id                uuid primary key,
    title             varchar(200)   not null,
    short_description varchar(300),
    description       text,
    isbn              varchar(20),
    format            varchar(20)    not null,
    language          varchar(10)    not null,
    price             numeric(12, 2) not null check (price >= 0),
    cover_image_url   varchar(500),
    stock_quantity    integer        not null check (stock_quantity >= 0),
    average_rating    numeric(3, 2)  not null default 0,
    copies_sold       bigint         not null default 0,
    created_at        timestamptz    not null,
    brand_id          uuid references brand (id)
);
create index idx_product_brand on product (brand_id);
create index idx_product_created_at on product (created_at desc);

create table product_author (
    product_id uuid not null references product (id),
    author_id  uuid not null references author (id),
    primary key (product_id, author_id)
);

create table product_category (
    product_id  uuid not null references product (id),
    category_id uuid not null references category (id),
    primary key (product_id, category_id)
);
create index idx_product_category_category on product_category (category_id);

create table address (
    id              uuid primary key,
    member_id       uuid         not null references member (id),
    first_name      varchar(80)  not null,
    last_name       varchar(80)  not null,
    email           varchar(160),
    line1           varchar(200) not null,
    line2           varchar(200),
    city            varchar(100) not null,
    state           varchar(100) not null,
    postal_code     varchar(20)  not null,
    country         varchar(2)   not null,
    phone           varchar(30)  not null,
    default_address boolean      not null default false,
    saved           boolean      not null default true,
    created_at      timestamptz  not null
);
create index idx_address_member on address (member_id);

create table cart_item (
    id         uuid primary key,
    member_id  uuid        not null references member (id),
    product_id uuid        not null references product (id),
    quantity   integer     not null check (quantity > 0),
    created_at timestamptz not null,
    unique (member_id, product_id)
);

create table coupon (
    code        varchar(40) primary key,
    percent_off integer     not null check (percent_off between 1 and 100),
    active      boolean     not null default true,
    expires_at  timestamptz
);

create table orders (
    id                      uuid primary key,
    member_id               uuid           not null references member (id),
    status                  varchar(20)    not null,
    items_total             numeric(12, 2) not null,
    tax                     numeric(12, 2) not null,
    delivery_charges        numeric(12, 2) not null,
    coupon_code             varchar(40),
    coupon_discount         numeric(12, 2) not null,
    gift_points_redeemed    integer        not null default 0,
    gift_points_discount    numeric(12, 2) not null,
    grand_total             numeric(12, 2) not null,
    shipping_address_id     uuid           not null references address (id),
    created_at              timestamptz    not null,
    cancellable_until       timestamptz    not null,
    cancelled_at            timestamptz,
    cancel_reason           varchar(500),
    estimated_delivery_date date
);
create index idx_orders_member_created on orders (member_id, created_at desc);

create table order_item (
    id                      uuid primary key,
    order_id                uuid           not null references orders (id),
    product_id              uuid           not null references product (id),
    quantity                integer        not null check (quantity > 0),
    unit_price              numeric(12, 2) not null,
    subtotal                numeric(12, 2) not null,
    estimated_delivery_date date
);
create index idx_order_item_order on order_item (order_id);

create table payment (
    id                     uuid primary key,
    order_id               uuid           not null references orders (id),
    method                 varchar(20)    not null,
    status                 varchar(20)    not null,
    amount                 numeric(12, 2) not null,
    masked_instrument      varchar(80),
    gateway_transaction_id varchar(80),
    failure_reason         varchar(200),
    idempotency_key        varchar(100)   not null,
    created_at             timestamptz    not null,
    refunded_at            timestamptz,
    unique (order_id, idempotency_key)
);

create table revoked_token (
    jti        varchar(64) primary key,
    expires_at timestamptz not null
);
