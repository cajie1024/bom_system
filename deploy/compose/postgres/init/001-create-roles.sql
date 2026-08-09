CREATE ROLE ringflow_app LOGIN PASSWORD 'ringflow_app_local';

CREATE SCHEMA IF NOT EXISTS ringflow AUTHORIZATION ringflow_migration;
GRANT CONNECT ON DATABASE ringflow TO ringflow_app;
GRANT USAGE ON SCHEMA ringflow TO ringflow_app;
ALTER DEFAULT PRIVILEGES FOR ROLE ringflow_migration IN SCHEMA ringflow
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ringflow_app;
ALTER DEFAULT PRIVILEGES FOR ROLE ringflow_migration IN SCHEMA ringflow
    GRANT USAGE, SELECT ON SEQUENCES TO ringflow_app;
