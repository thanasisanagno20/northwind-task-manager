-- One row per one-off data load (the demo seed). The marker is what makes a load run once per database:
-- it is not repeated on restart, nor after its rows have been deleted.
create table data_seed (
    name       varchar(64) primary key,
    applied_at timestamptz not null
);
