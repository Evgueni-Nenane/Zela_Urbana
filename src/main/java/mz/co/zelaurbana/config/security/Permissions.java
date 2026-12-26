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
    public static final String DISTRIBUTE_OCCURRENCE = "DISTRIBUTE_OCCURRENCE";
    public static final String VIEW_ALL_OCCURRENCES = "VIEW_ALL_OCCURRENCES";

    public static final String RESPOND_ASSIGNED_OCCURRENCE = "RESPOND_ASSIGNED_OCCURRENCE";
    public static final String TRIAGE_OCCURRENCE = "TRIAGE_OCCURRENCE";
    public static final String UPDATE_OCCURRENCE_STATUS = "UPDATE_OCCURRENCE_STATUS";
    public static final String VIEW_TEAM_OCCURRENCES = "VIEW_TEAM_OCCURRENCES";
    public static final String VIEW_DERIVATION_OCCURRENCES = "VIEW_DERIVATION_OCCURRENCES";

    public static final List<Definition> ALL = List.of(
            new Definition(MANAGE_USERS, "Gerir utilizadores da plataforma", false),
            new Definition(MANAGE_CATEGORIES, "Gerir categorias de ocorrências", false),
            new Definition(MANAGE_ENTITIES, "Registar e gerir entidades responsáveis", false),
            new Definition(MANAGE_GLOBAL_ROLES, "Criar e gerir roles globais", false),
            new Definition(MANAGE_OCCURRENCES, "Editar e remover qualquer ocorrência", false),
            new Definition(DISTRIBUTE_OCCURRENCE, "Distribuir ocorrências entre entidades elegíveis", false),
            new Definition(VIEW_ALL_OCCURRENCES, "Consultar todas as ocorrências", false),
            new Definition(RESPOND_ASSIGNED_OCCURRENCE, "Aceitar ou recusar ocorrências atribuídas à própria entidade", true),
            new Definition(TRIAGE_OCCURRENCE, "Fazer triagem e seleccionar equipa na própria derivação", true),
            new Definition(UPDATE_OCCURRENCE_STATUS, "Actualizar o estado de ocorrências da própria equipa", true),
            new Definition(VIEW_TEAM_OCCURRENCES, "Consultar ocorrências atribuídas à própria equipa", true),
            new Definition(VIEW_DERIVATION_OCCURRENCES, "Consultar ocorrências da própria derivação", true)
    );

    private Permissions() {
    }

    public record Definition(String name, String description, boolean entityAssignable) {
    }
}
