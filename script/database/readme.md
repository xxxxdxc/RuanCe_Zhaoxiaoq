# Database naming

The installation is fresh, so the schema is created with the new names from the start.

Before a release, run `inventory.sql` against the schema and confirm that no legacy-prefixed table or column remains.

Migration scripts are allowed to mention legacy names because they map old data to new names. This directory is excluded from `script/check/naming.sh`.

`migrate.sh` is a placeholder for future historical data migration. It does not run on a fresh installation.
