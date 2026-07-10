create table incident_event (
    id uuid primary key,
    service_name varchar(100) not null,
    environment varchar(50) not null,
    endpoint varchar(500) not null,
    http_method varchar(10) not null,
    status_code integer not null,
    trace_id varchar(100) not null,
    request_id varchar(100) not null,
    error_message text not null,
    stack_trace text not null,
    occurred_at timestamptz not null,
    commit_hash varchar(100),
    deployment_version varchar(100),
    severity varchar(20) not null,
    status varchar(20) not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index idx_incident_event_occurred_at on incident_event (occurred_at desc);
create index idx_incident_event_status on incident_event (status);
