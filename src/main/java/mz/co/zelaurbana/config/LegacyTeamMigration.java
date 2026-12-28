package mz.co.zelaurbana.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arquiva os dados do modelo operacional de equipas em tabelas {@code legacy_*}
 * antes de remover as colunas e tabelas antigas, já que o projecto não usa
 * ferramentas de migração automática.
 */
@Component
@Order(0)
public class LegacyTeamMigration implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;

    public LegacyTeamMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (tableExists("operational_team") && !tableExists("legacy_operational_team")) {
            jdbcTemplate.execute(
                    "create table legacy_operational_team as table operational_team");
        }
        if (tableExists("team_assignment") && !tableExists("legacy_team_assignment")) {
            jdbcTemplate.execute(
                    "create table legacy_team_assignment as table team_assignment");
        }
        if (tableExists("occurrence") && columnExists("occurrence", "team_id")
                && !tableExists("legacy_occurrence_team")) {
            jdbcTemplate.execute("""
                    create table legacy_occurrence_team as
                    select occurrence_id, team_id from occurrence where team_id is not null
                    """);
        }
        if (tableExists("users") && columnExists("users", "team_id")
                && !tableExists("legacy_user_team")) {
            jdbcTemplate.execute("""
                    create table legacy_user_team as
                    select user_id, team_id from users where team_id is not null
                    """);
        }

        jdbcTemplate.execute("alter table if exists occurrence drop column if exists team_id");
        jdbcTemplate.execute("alter table if exists users drop column if exists team_id");
        jdbcTemplate.execute("drop table if exists team_assignment");
        jdbcTemplate.execute("drop table if exists operational_team");

        if (tableExists("occurrence_assignment")) {
            jdbcTemplate.execute("""
                    alter table occurrence_assignment
                    drop constraint if exists occurrence_assignment_refusal_reason_check
                    """);
            jdbcTemplate.execute("""
                    alter table occurrence_assignment
                    add constraint occurrence_assignment_refusal_reason_check
                    check (refusal_reason in (
                        'OUTSIDE_COMPETENCE',
                        'TERRITORIAL_IMPOSSIBILITY',
                        'DUPLICATE_OCCURRENCE',
                        'INSUFFICIENT_INFORMATION',
                        'OTHER',
                        'INSUFFICIENT_HUMAN_RESOURCES',
                        'LACK_EQUIPMENT',
                        'TECHNICAL_LIMITATION',
                        'INCOMPATIBLE_COMPETENCIES'
                    ))
                    """);
        }
    }

    private boolean tableExists(String tableName) {
        Boolean exists = jdbcTemplate.queryForObject(
                "select to_regclass(?) is not null", Boolean.class, tableName);
        return Boolean.TRUE.equals(exists);
    }

    private boolean columnExists(String tableName, String columnName) {
        Boolean exists = jdbcTemplate.queryForObject("""
                select exists (
                    select 1 from information_schema.columns
                    where table_schema = current_schema()
                      and table_name = ?
                      and column_name = ?
                )
                """, Boolean.class, tableName, columnName);
        return Boolean.TRUE.equals(exists);
    }
}
