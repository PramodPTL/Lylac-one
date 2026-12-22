-- Audit PERF-01: ids come from one database sequence per table instead of the SM_SEQUENCER table.
--
-- Hibernate ran the SM_SEQUENCER table generator on a second, isolated connection while the request
-- already held one. With as many parallel writes as the pool had connections, every request waited for
-- a second connection that never came, until the pool timed out (audit: 132 of 500 parallel product
-- creations failed). A sequence is read on the request's own connection.
--
-- For each of the 80 tables this creates <table>_seq with INCREMENT BY 50 (the entities' allocationSize,
-- pooled-lo: one nextval reserves 50 ids) and starts it just above the table's highest id, so no id is
-- used twice. SM_SEQUENCER is left as it is and is no longer read. Nothing is deleted or rewritten.
--
-- The third column is the SM_SEQUENCER row that served the table before, for the record.

DO $$
DECLARE
    r record;
    pk text;
    next_id bigint;
BEGIN
    FOR r IN SELECT * FROM (VALUES
        ('catalog_seq', 'catalog', 'CATALOG_SEQ_NEXT_VAL'),
        ('catalog_entry_seq', 'catalog_entry', 'CATALOG_ENT_SEQ_NEXT_VAL'),
        ('category_seq', 'category', 'CATEGORY_SEQ_NEXT_VAL'),
        ('category_description_seq', 'category_description', 'category_description_seq'),
        ('content_seq', 'content', 'CONTENT_SEQ_NEXT_VAL'),
        ('content_description_seq', 'content_description', 'content_description_seq'),
        ('country_seq', 'country', 'COUNTRY_SEQ_NEXT_VAL'),
        ('country_description_seq', 'country_description', 'country_description_seq'),
        ('currency_seq', 'currency', 'CURRENCY_SEQ_NEXT_VAL'),
        ('customer_seq', 'customer', 'CUSTOMER_SEQ_NEXT_VAL'),
        ('customer_attribute_seq', 'customer_attribute', 'CUST_ATTR_SEQ_NEXT_VAL'),
        ('customer_opt_val_description_seq', 'customer_opt_val_description', 'customer_option_value_description_seq'),
        ('customer_optin_seq', 'customer_optin', 'CUST_OPT_SEQ_NEXT_VAL'),
        ('customer_option_seq', 'customer_option', 'CUSTOMER_OPTION_SEQ_NEXT_VAL'),
        ('customer_option_desc_seq', 'customer_option_desc', 'customer_option_description_seq'),
        ('customer_option_set_seq', 'customer_option_set', 'CUST_OPTSET_SEQ_NEXT_VAL'),
        ('customer_option_value_seq', 'customer_option_value', 'CUSTOMER_OPT_VAL_SEQ_NEXT_VAL'),
        ('customer_review_seq', 'customer_review', 'CUSTOMER_REVIEW_SEQ_NEXT_VAL'),
        ('customer_review_description_seq', 'customer_review_description', 'custome_review_description_seq'),
        ('file_history_seq', 'file_history', 'FILE_HISTORY_ID_NEXT_VALUE'),
        ('geozone_seq', 'geozone', 'GEOZONE_SEQ_NEXT_VAL'),
        ('geozone_description_seq', 'geozone_description', 'geozone_description_seq'),
        ('language_seq', 'language', 'LANG_SEQ_NEXT_VAL'),
        ('manufacturer_seq', 'manufacturer', 'MANUFACT_SEQ_NEXT_VAL'),
        ('manufacturer_description_seq', 'manufacturer_description', 'manufacturer_description_seq'),
        ('merchant_configuration_seq', 'merchant_configuration', 'MERCH_CONF_SEQ_NEXT_VAL'),
        ('merchant_log_seq', 'merchant_log', 'MR_LOG_SEQ_NEXT_VAL'),
        ('merchant_store_seq', 'merchant_store', 'STORE_SEQ_NEXT_VAL'),
        ('module_configuration_seq', 'module_configuration', 'MOD_CONF_SEQ_NEXT_VAL'),
        ('optin_seq', 'optin', 'OPTIN_SEQ_NEXT_VAL'),
        ('order_account_seq', 'order_account', 'ORDER_ACCOUNT_ID_NEXT_VALUE'),
        ('order_account_product_seq', 'order_account_product', 'ORDERACCOUNTPRODUCT_SEQ_NEXT_VAL'),
        ('order_attribute_seq', 'order_attribute', 'ORDER_ATTR_ID_NEXT_VALUE'),
        ('order_product_seq', 'order_product', 'ORDER_PRODUCT_ID_NEXT_VALUE'),
        ('order_product_attribute_seq', 'order_product_attribute', 'ORDER_PRODUCT_ATTR_ID_NEXT_VAL'),
        ('order_product_download_seq', 'order_product_download', 'ORDER_PRODUCT_DL_ID_NEXT_VALUE'),
        ('order_product_price_seq', 'order_product_price', 'ORDER_PRD_PRICE_ID_NEXT_VAL'),
        ('order_status_history_seq', 'order_status_history', 'STATUS_HIST_ID_NEXT_VALUE'),
        ('order_total_seq', 'order_total', 'ORDER_TOTAL_ID_NEXT_VALUE'),
        ('orders_seq', 'orders', 'ORDER_ID_SEQ_NEXT_VAL'),
        ('permission_seq', 'permission', 'PERMISSION_SEQ_NEXT_VAL'),
        ('product_seq', 'product', 'PRODUCT_SEQ_NEXT_VAL'),
        ('product_attribute_seq', 'product_attribute', 'PRODUCT_ATTR_SEQ_NEXT_VAL'),
        ('product_availability_seq', 'product_availability', 'PRODUCT_AVAIL_SEQ_NEXT_VAL'),
        ('product_description_seq', 'product_description', 'product_description_seq'),
        ('product_digital_seq', 'product_digital', 'PRODUCT_DGT_SEQ_NEXT_VAL'),
        ('product_image_seq', 'product_image', 'PRODUCT_IMG_SEQ_NEXT_VAL'),
        ('product_image_description_seq', 'product_image_description', 'product_image_description_seq'),
        ('product_option_seq', 'product_option', 'PRODUCT_OPTION_SEQ_NEXT_VAL'),
        ('product_option_desc_seq', 'product_option_desc', 'product_option_description_seq'),
        ('product_option_set_seq', 'product_option_set', 'PRODUCT_OPT_SET_SEQ_NEXT_VAL'),
        ('product_option_value_seq', 'product_option_value', 'PRODUCT_OPT_VAL_SEQ_NEXT_VAL'),
        ('product_option_value_description_seq', 'product_option_value_description', 'product_option_value_description_seq'),
        ('product_price_seq', 'product_price', 'PRODUCT_PRICE_SEQ_NEXT_VAL'),
        ('product_price_description_seq', 'product_price_description', 'product_price_description_seq'),
        ('product_relationship_seq', 'product_relationship', 'PRODUCT_RELATION_SEQ_NEXT_VAL'),
        ('product_review_seq', 'product_review', 'PRODUCT_REVIEW_SEQ_NEXT_VAL'),
        ('product_review_description_seq', 'product_review_description', 'product_review_description_seq'),
        ('product_type_seq', 'product_type', 'PRD_TYPE_SEQ_NEXT_VAL'),
        ('product_type_description_seq', 'product_type_description', 'product_type_description_seq'),
        ('product_var_image_seq', 'product_var_image', 'PRD_VAR_IMG_SEQ_NEXT_VAL'),
        ('product_var_image_description_seq', 'product_var_image_description', 'product_var_image_desc_seq'),
        ('product_variant_seq', 'product_variant', 'PRODUCT_VAR_SEQ_NEXT_VAL'),
        ('product_variant_group_seq', 'product_variant_group', 'PRODUCT_VAR_GROUP_SEQ_NEXT_VAL'),
        ('product_variation_seq', 'product_variation', 'PRODUCT_VARIN_SEQ_NEXT_VAL'),
        ('shiping_origin_seq', 'shiping_origin', 'SHP_ORIG_SEQ_NEXT_VAL'),
        ('shipping_quote_seq', 'shipping_quote', 'SHIP_QUOTE_ID_NEXT_VALUE'),
        ('shopping_cart_seq', 'shopping_cart', 'SHP_CRT_SEQ_NEXT_VAL'),
        ('shopping_cart_attr_item_seq', 'shopping_cart_attr_item', 'SHP_CRT_ATTR_ITM_SEQ_NEXT_VAL'),
        ('shopping_cart_item_seq', 'shopping_cart_item', 'SHP_CRT_ITM_SEQ_NEXT_VAL'),
        ('sm_group_seq', 'sm_group', 'GROUP_SEQ_NEXT_VAL'),
        ('sm_transaction_seq', 'sm_transaction', 'TRANSACT_SEQ_NEXT_VAL'),
        ('system_configuration_seq', 'system_configuration', 'SYST_CONF_SEQ_NEXT_VAL'),
        ('system_notification_seq', 'system_notification', 'SYST_NOTIF_SEQ_NEXT_VAL'),
        ('tax_class_seq', 'tax_class', 'TX_CLASS_SEQ_NEXT_VAL'),
        ('tax_rate_seq', 'tax_rate', 'TAX_RATE_ID_NEXT_VALUE'),
        ('tax_rate_description_seq', 'tax_rate_description', 'taxrate_description_seq'),
        ('users_seq', 'users', 'USER_SEQ_NEXT_VAL'),
        ('zone_seq', 'zone', 'ZONE_SEQ_NEXT_VAL'),
        ('zone_description_seq', 'zone_description', 'zone_description_seq')
    ) AS t(seq, tbl, old_row)
    LOOP
        SELECT a.attname INTO pk
          FROM pg_index i
          JOIN pg_attribute a ON a.attrelid = i.indrelid AND a.attnum = ANY (i.indkey)
         WHERE i.indrelid = format('salesmanager.%I', r.tbl)::regclass
           AND i.indisprimary;
        IF pk IS NULL THEN
            RAISE EXCEPTION 'PERF-01: table salesmanager.% has no primary key', r.tbl;
        END IF;
        EXECUTE format('SELECT COALESCE(MAX(%I), 0) + 1 FROM salesmanager.%I', pk, r.tbl) INTO next_id;
        EXECUTE format('CREATE SEQUENCE salesmanager.%I INCREMENT BY 50 MINVALUE 1 START WITH %s', r.seq, next_id);
    END LOOP;
END
$$;
