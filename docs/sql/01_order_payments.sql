-- Pagos / abonos por pedido (aplicado en Supabase como migraciones
-- "add_order_payments" y "grant_order_payments_to_authenticated").
-- Solo owner y admin pueden ver y registrar pagos. Los pagos no se editan ni se borran: se anulan.

create table public.order_payments (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete restrict,
  amount_cop integer not null check (amount_cop > 0),
  method text not null check (method in ('cash','transfer','nequi','daviplata','card','other')),
  note text check (note is null or char_length(note) <= 300),
  paid_at timestamptz not null default now(),
  recorded_by uuid not null default auth.uid(),
  created_at timestamptz not null default now(),
  voided_at timestamptz,
  voided_by uuid
);

create index order_payments_order_id_idx on public.order_payments (order_id);

alter table public.order_payments enable row level security;
revoke all on public.order_payments from anon;
grant select, insert on public.order_payments to authenticated;
grant update (voided_at) on public.order_payments to authenticated;

create policy order_payments_admin_select on public.order_payments
  for select to authenticated
  using (exists (
    select 1 from public.admin_users au
    where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')
  ));

create policy order_payments_admin_insert on public.order_payments
  for insert to authenticated
  with check (
    recorded_by = (select auth.uid())
    and voided_at is null and voided_by is null
    and exists (
      select 1 from public.admin_users au
      where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')
    )
  );

create policy order_payments_admin_void on public.order_payments
  for update to authenticated
  using (exists (
    select 1 from public.admin_users au
    where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')
  ))
  with check (exists (
    select 1 from public.admin_users au
    where au.user_id = (select auth.uid()) and au.active = true and au.role in ('owner','admin')
  ));

-- Un abono no puede superar el saldo pendiente del pedido.
create or replace function public.order_payments_before_insert()
returns trigger language plpgsql set search_path = '' as $$
declare v_total bigint; v_paid bigint;
begin
  perform 1 from public.orders o where o.id = new.order_id for update;
  select coalesce(sum(i.line_total_cop), 0) into v_total
    from public.order_items i where i.order_id = new.order_id;
  select coalesce(sum(p.amount_cop), 0) into v_paid
    from public.order_payments p where p.order_id = new.order_id and p.voided_at is null;
  if v_paid + new.amount_cop > v_total then
    raise exception 'El abono supera el saldo pendiente del pedido (saldo: %)', v_total - v_paid
      using errcode = '23514';
  end if;
  return new;
end; $$;

-- Un abono solo se puede anular (no editar).
create or replace function public.order_payments_before_update()
returns trigger language plpgsql set search_path = '' as $$
begin
  if old.voided_at is not null then raise exception 'El abono ya esta anulado'; end if;
  if new.id <> old.id or new.order_id <> old.order_id or new.amount_cop <> old.amount_cop
     or new.method <> old.method or new.note is distinct from old.note
     or new.paid_at <> old.paid_at or new.recorded_by <> old.recorded_by
     or new.created_at <> old.created_at then
    raise exception 'Un abono no se puede editar; solo anular';
  end if;
  if new.voided_at is null then raise exception 'Solo se permite anular el abono'; end if;
  new.voided_by := auth.uid();
  new.voided_at := now();
  return new;
end; $$;

revoke all on function public.order_payments_before_insert() from public, anon, authenticated;
revoke all on function public.order_payments_before_update() from public, anon, authenticated;

create trigger order_payments_before_insert before insert on public.order_payments
  for each row execute function public.order_payments_before_insert();
create trigger order_payments_before_update before update on public.order_payments
  for each row execute function public.order_payments_before_update();
