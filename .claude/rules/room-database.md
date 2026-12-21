---
paths:
  - "core/database/**"
---

## Description

Reglas para entidades, DAOs, migraciones y tests de Room KMP en `:core:database`. Ver [docs/ROOM_KMP.md](../../docs/ROOM_KMP.md) y [docs/DATABASE_MIGRATIONS.md](../../docs/DATABASE_MIGRATIONS.md).

## Always do

- Mantén `@ConstructedBy(GasGuruDatabaseConstructor::class)` en `GasGuruDatabase` y deja que Room KSP genere el `actual`.
- Escribe las migraciones y `RoomDatabase.Callback` sobre la API KMP `SQLiteConnection` (`connection.execSQL(...)`).
- Usa `kotlin.time.Clock` para timestamps por defecto en entidades (nunca `System.currentTimeMillis()`).
- Actualiza `user-data` mediante `@Insert(IGNORE)` + `@Update` a través de `OfflineUserDataRepository.upsertUserData()`.
- Cuando una tabla nueva necesite datos iniciales, inicialízalos tanto en `RoomDatabase.Callback.onCreate` (fresh install) como en la migración correspondiente (usuarios existentes).
- Si necesitas que `OnConflictStrategy.REPLACE` actúe como upsert sobre un campo de negocio, haz que ese campo sea `@PrimaryKey` o tenga restricción `UNIQUE`.
- Añade un test de migración en `core/database/src/jvmTest/.../DatabaseMigrationTest.kt` con `BundledSQLiteDriver` y documenta el cambio en `docs/DATABASE_MIGRATIONS.md`.

## Never do

- Nunca uses `OnConflictStrategy.REPLACE` en `UserDataDao`: SQLite hace DELETE + INSERT y dispara `onDelete = CASCADE` borrando silenciosamente todos los vehículos del usuario.
- Nunca escribas manualmente el `actual object GasGuruDatabaseConstructor` ni uses `SupportSQLiteDatabase`.
- Nunca pongas tests de Room con `BundledSQLiteDriver` en `commonTest` o `androidUnitTest` (solo funcionan en `jvmTest`).
