-- Storefront plan R6, §16.3 (ADR 0048): daily counters per store, event and target. No customer,
-- session, address or device is stored, so nothing here can be tied to a person. A missing target
-- is stored as '' because every column but count is part of the key.
create table if not exists lylac_storefront.storefront_daily_count (
    merchant_id integer not null,
    day date not null,
    event varchar(30) not null,
    target_type varchar(20) not null default '',
    target_id varchar(120) not null default '',
    count bigint not null default 0,
    constraint storefront_daily_count_pk primary key (merchant_id, day, event, target_type, target_id),
    constraint storefront_daily_count_event_chk check (event in ('SECTION_SEEN', 'BANNER_CLICK', 'PRODUCT_VIEW',
        'ADD_TO_CART', 'SEARCH', 'SEARCH_NO_RESULT', 'OFFER_COPIED', 'OFFER_APPLIED', 'CHECKOUT_STARTED')),
    constraint storefront_daily_count_target_chk check (target_type in ('', 'SECTION', 'PRODUCT', 'TERM', 'OFFER')),
    constraint storefront_daily_count_count_chk check (count >= 0)
);

create index if not exists storefront_daily_count_store_day_idx
    on lylac_storefront.storefront_daily_count (merchant_id, day);
