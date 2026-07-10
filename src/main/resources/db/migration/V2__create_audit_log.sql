create table audit_log (
    id uuid primary key,
    incident_id uuid not null references incident_event (id),
    agent_id varchar(100) not null,
    agent_role varchar(100) not null,
    tool_name varchar(200) not null,
    request_time timestamptz not null,
    request_params_summary text,
    result_status varchar(20) not null,
    error_message text,
    approval_id varchar(100),
    duration_ms bigint not null
);

create index idx_audit_log_incident_id on audit_log (incident_id);
create index idx_audit_log_agent_id on audit_log (agent_id);
create index idx_audit_log_request_time on audit_log (request_time desc);
