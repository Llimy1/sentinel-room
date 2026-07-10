create table approval_request (
    id uuid primary key,
    token varchar(200) not null unique,
    incident_id uuid not null references incident_event (id),
    agent_id varchar(100) not null,
    agent_role varchar(100) not null,
    tool_name varchar(200) not null,
    params_json text,
    status varchar(20) not null,
    requested_at timestamptz not null,
    expires_at timestamptz not null,
    executed_at timestamptz
);

create index idx_approval_request_token on approval_request (token);
create index idx_approval_request_incident_id on approval_request (incident_id);
