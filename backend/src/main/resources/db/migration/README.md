# Flyway Database Migration Scripts
#
# Migration files should follow the naming convention:
#   V{version}__{description}.sql
#   e.g. V1__create_users_table.sql
#
# Flyway will automatically apply migrations in version order.
# Do NOT modify or delete applied migration files.
#
# This directory will be populated during System Design phase
# after the database schema has been finalized.

Current latest migration: `V13__payment_integrity.sql` adds payment constraints,
one-transaction-per-order uniqueness, unique provider transaction index, and pending index.
