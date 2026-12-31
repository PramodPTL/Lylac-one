-- Pharmacies that agreed to be listed on Lylac-One's own pages /medicines and /pharmacies (brand
-- site plan, module 6.1). A row means the pharmacy agreed; no row means it is not listed, so every
-- existing and new pharmacy starts unlisted.
CREATE TABLE lylac_storefront.store_directory_listing (
    merchant_id integer      PRIMARY KEY,
    listed_at   timestamp(6) with time zone NOT NULL DEFAULT now(),
    -- the user who agreed for the pharmacy
    listed_by   varchar(100) NOT NULL,
    CONSTRAINT fk_directory_listing_store FOREIGN KEY (merchant_id)
        REFERENCES salesmanager.merchant_store (merchant_id) ON DELETE CASCADE
);
