-- Migration: Add user FCM tokens table and RLS policies for Push Notifications
create table if not exists public.user_fcm_tokens (
    id uuid default gen_random_uuid() primary key,
    user_id uuid references auth.users(id) on delete cascade not null,
    fcm_token text unique not null,
    device_info text,
    updated_at timestamptz default now() not null
);

-- Enable RLS
alter table public.user_fcm_tokens enable row level security;

-- RLS Policies
create policy "Users can insert their own FCM tokens"
    on public.user_fcm_tokens for insert
    with check (auth.uid() = user_id);

create policy "Users can view their own FCM tokens"
    on public.user_fcm_tokens for select
    using (auth.uid() = user_id);

create policy "Users can update their own FCM tokens"
    on public.user_fcm_tokens for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

create policy "Users can delete their own FCM tokens"
    on public.user_fcm_tokens for delete
    using (auth.uid() = user_id);

-- Index for fast lookup by user_id
create index if not exists idx_user_fcm_tokens_user_id on public.user_fcm_tokens(user_id);
