package mz.co.zelaurbana.config.security;

import java.util.List;

/**
 * Catálogo de permissões do sistema. Cada permissão representa uma operação
 * real; as roles são configuradas pelo administrador a partir desta lista.
 */
public final class Permissions {

    public static final String MANAGE_USERS = "MANAGE_USERS";
    public static final String MANAGE_CATEGORIES = "MANAGE_CATEGORIES";
    public static final String MANAGE_ENTITIES = "MANAGE_ENTITIES";
    public static final String MANAGE_GLOBAL_ROLES = "MANAGE_GLOBAL_ROLES";
    public static final String MANAGE_OCCURRENCES = "MANAGE_OCCURRENCES";
    public static final String VIEW_ALL_OCCURRENCES = "VIEW_ALL_OCCURRENCES";

    public static final String RESPOND_ASSIGNED_OCCURRENCE = "RESPOND_ASSIGNED_OCCURRENCE";
    public static final String UPDATE_OCCURRENCE_STATUS = "UPDATE_OCCURRENCE_STATUS";
    public static final String VIEW_DERIVATION_OCCURRENCES = "VIEW_DERIVATION_OCCURRENCES";
    public static final String DISTRIBUTE_OCCURRENCE = "DISTRIBUTE_OCCURRENCE";
    public static final String FORWARD_OCCURRENCE = "FORWARD_OCCURRENCE";
    public static final String VIEW_AUDIT_LOGS = "VIEW_AUDIT_LOGS";

    /** Permissões removidas do modelo operacional, limpas pelo seed. */
    public static final List<String> OBSOLETE = List.of(
            "TRIAGE_OCCURRENCE",
            "VIEW_TEAM_OCCURRENCES");

    public static final List<Definition> ALL = List.of(
            new Definition(MANAGE_USERS, "Gerir utilizadores da plataforma", false),
            new Definition(MANAGE_CATEGORIES, "Gerir categorias de ocorrências", false),
            new Definition(MANAGE_ENTITIES, "Registar e gerir entidades responsáveis", false),
            new Definition(MANAGE_GLOBAL_ROLES, "Criar e gerir roles globais", false),
            new Definition(MANAGE_OCCURRENCES, "Editar e remover qualquer ocorrência", false),
            new Definition(VIEW_ALL_OCCURRENCES, "Consultar todas as ocorrências", false),
            new Definition(RESPOND_ASSIGNED_OCCURRENCE,
                    "Aceitar ou recusar ocorrências atribuídas à própria entidade", true),
            new Definition(UPDATE_OCCURRENCE_STATUS,
                    "Acompanhar o estado de ocorrências da própria derivação", true),
            new Definition(VIEW_DERIVATION_OCCURRENCES,
                    "Consultar ocorrências atribuídas à própria derivação", true),
            new Definition(DISTRIBUTE_OCCURRENCE,
                    "Distribuir ocorrências entre entidades elegíveis", true),
            new Definition(FORWARD_OCCURRENCE,
                    "Reencaminhar ocorrências da própria derivação", true),
            new Definition(VIEW_AUDIT_LOGS,
                    "Consultar o registo de auditoria do sistema", false)
    );

    private Permissions() {
    }

    public record Definition(String name, String description, boolean entityAssignable) {
    }
}
