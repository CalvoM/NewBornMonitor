-- Schema definition for NewBorn Monitor Cloud Backend (Compatible with Supabase / PostgreSQL / REST backend)
create table if not exists babies (
  id          serial primary key,
  owner_id    uuid not null,
  name        text not null,
  birth_date  date
);

create table if not exists sleeping_records (
  id           serial primary key,
  baby_id      int references babies(id) not null,
  start_time   timestamptz not null,
  end_time     timestamptz,
  updated_at   timestamptz not null default now()
);

create table if not exists breastfeeding_records (
  id           serial primary key,
  baby_id      int references babies(id) not null,
  start_time   timestamptz not null,
  stop_time    timestamptz not null,
  side         text not null,
  updated_at   timestamptz not null default now()
);

create table if not exists milestone_records (
  id           serial primary key,
  baby_id      int references babies(id) not null,
  title        text not null,
  description  text,
  image_url    text,
  recorded_at  timestamptz not null,
  updated_at   timestamptz not null default now()
);

create table if not exists diaper_change_records (
  id           serial primary key,
  baby_id      int references babies(id) not null,
  recorded_at  timestamptz not null,
  notes        text,
  updated_at   timestamptz not null default now()
);
