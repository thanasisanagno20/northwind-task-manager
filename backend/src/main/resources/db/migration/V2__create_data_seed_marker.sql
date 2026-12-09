-- One row per one-off data load (the demo seed). The marker is what makes a load run once per database:
-- it is not repeated on restart, nor after its rows have been deleted.
create table data_seed (
    -- Name of the load, for example 'demo-tasks-v1'. Being the primary key, it can be claimed only once.
    name       varchar(64) primary key,
    -- When it was loaded.
    applied_at timestamptz not null
);
