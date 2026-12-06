-- One row per demo seat, a Keycloak user named demo-NN. A lease is active while expires_at is in
-- the future; keycloak_id and session_id are bound by the visitor's first call after sign-in.

create table demo_leases (
    username varchar(255) not null,
    keycloak_id varchar(255),
    session_id varchar(255),
    started_at timestamptz,
    expires_at timestamptz,
    seeded boolean not null default false,
    constraint pk_demo_leases primary key (username)
);
