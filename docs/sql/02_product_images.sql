-- Fotos de productos (aplicado en Supabase como migración "product_images_and_catalog_admin").
-- Bucket público de lectura; solo owner y admin pueden subir, cambiar o borrar fotos.
-- La edición de precios y productos usa la política existente products_admin_manage.

alter table public.products add column if not exists image_url text
  check (image_url is null or char_length(image_url) <= 500);

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('product-images', 'product-images', true, 2097152, array['image/jpeg','image/png','image/webp'])
on conflict (id) do nothing;

create policy product_images_admin_insert on storage.objects
  for insert to authenticated
  with check (bucket_id = 'product-images' and exists (
    select 1 from public.admin_users au
    where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')));

create policy product_images_admin_update on storage.objects
  for update to authenticated
  using (bucket_id = 'product-images' and exists (
    select 1 from public.admin_users au
    where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')))
  with check (bucket_id = 'product-images' and exists (
    select 1 from public.admin_users au
    where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')));

create policy product_images_admin_delete on storage.objects
  for delete to authenticated
  using (bucket_id = 'product-images' and exists (
    select 1 from public.admin_users au
    where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')));
