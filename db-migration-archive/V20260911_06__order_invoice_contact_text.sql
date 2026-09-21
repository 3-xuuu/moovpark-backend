-- Ma hoa lien he khach mua ve (guest_orders.guest_phone/guest_email) + thong tin
-- xuat hoa don (invoice_email/invoice_address o guest_orders, invoices,
-- event_registrations, tuition_payment_intents, invoice_subscriptions + email/
-- address/phone_number cua invoice_subscriptions). Khong co query tra cuu ->
-- chi noi cot, backfill do plaintext boi PiiIndexBackfill. GOTCHA ddl-auto: xem _03.
ALTER TABLE guest_orders            ALTER COLUMN guest_phone TYPE TEXT, ALTER COLUMN guest_email TYPE TEXT,
                                    ALTER COLUMN invoice_address TYPE TEXT, ALTER COLUMN invoice_email TYPE TEXT;
ALTER TABLE invoices                ALTER COLUMN invoice_address TYPE TEXT, ALTER COLUMN invoice_email TYPE TEXT;
ALTER TABLE event_registrations     ALTER COLUMN invoice_address TYPE TEXT, ALTER COLUMN invoice_email TYPE TEXT;
ALTER TABLE tuition_payment_intents ALTER COLUMN invoice_address TYPE TEXT, ALTER COLUMN invoice_email TYPE TEXT;
ALTER TABLE invoice_subscriptions   ALTER COLUMN email TYPE TEXT, ALTER COLUMN address TYPE TEXT,
                                    ALTER COLUMN phone_number TYPE TEXT, ALTER COLUMN invoice_email TYPE TEXT;
