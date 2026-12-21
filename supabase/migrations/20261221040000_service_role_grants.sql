-- Edge Functions use the service role key; it still needs table privileges.
-- The key is server-only and never embedded in the Android app.

grant usage on schema public to service_role;
grant select, insert, update, delete on all tables in schema public to service_role;
grant usage, select on all sequences in schema public to service_role;