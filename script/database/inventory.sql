-- Read-only inventory for legacy-prefixed database objects.
select table_schema, table_name, column_name
from information_schema.columns
where table_name like 'tb\_%' escape '\'
   or column_name like 'tb\_%' escape '\'
order by table_schema, table_name, column_name;
