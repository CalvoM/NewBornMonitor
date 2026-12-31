-- Add optional activity notes and support for formula or expressed-milk bottles.
alter table sleeping_records add column if not exists notes text;
alter table breastfeeding_records add column if not exists notes text;

create table if not exists bottle_feeding_records (
  id           serial primary key,
  baby_id      int references babies(id) not null,
  content      text not null check (content in ('formula', 'pumped_milk')),
  amount       double precision not null check (amount > 0),
  unit         text not null check (unit in ('ml', 'oz')),
  recorded_at  timestamptz not null,
  pumped_at    timestamptz,
  notes        text,
  updated_at   timestamptz not null default now(),
  check (content = 'pumped_milk' or pumped_at is null)
);
