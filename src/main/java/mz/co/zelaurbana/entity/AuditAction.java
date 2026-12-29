package mz.co.zelaurbana.entity;

/**
 * Catálogo de acções auditáveis. Cada acção identifica claramente a operação
 * registada e possui um rótulo legível para apresentação.
 */
public enum AuditAction {

    USER_LOGIN("Início de sessão"),
    USER_REGISTERED("Registo de cidadão"),
    USER_CREATED("Criação de utilizador"),
    USER_UPDATED("Actualização de utilizador"),
    USER_ORGANIZATION_UPDATED("Colocação organizacional actualizada"),
    USER_PASSWORD_CHANGED("Alteração de password"),
    USER_DELETED("Remoção de utilizador"),

    CATEGORY_CREATED("Criação de categoria"),
    CATEGORY_UPDATED("Actualização de categoria"),
    CATEGORY_DELETED("Remoção de categoria"),

    ROLE_CREATED("Criação de perfil"),
    ROLE_UPDATED("Actualização de perfil"),
    ROLE_DELETED("Remoção de perfil"),

    ENTITY_CREATED("Criação de entidade responsável"),
    ENTITY_UPDATED("Actualização de entidade responsável"),
    ENTITY_SCOPE_ADDED("Adição de âmbito territorial à entidade"),
    ENTITY_SCOPE_REMOVED("Remoção de âmbito territorial da entidade"),

    DERIVATION_CREATED("Criação de derivação"),
    DERIVATION_UPDATED("Actualização de derivação"),
    DERIVATION_DELETED("Remoção de derivação"),
    DERIVATION_SCOPE_ADDED("Adição de âmbito territorial à derivação"),
    DERIVATION_SCOPE_REMOVED("Remoção de âmbito territorial da derivação"),

    OCCURRENCE_CREATED("Registo de ocorrência"),
    OCCURRENCE_UPDATED("Actualização de ocorrência"),
    OCCURRENCE_DELETED("Remoção de ocorrência"),
    OCCURRENCE_STATUS_CHANGED("Alteração de estado da ocorrência"),
    OCCURRENCE_ASSIGNED("Atribuição de ocorrência a entidade"),
    OCCURRENCE_REDISTRIBUTED("Redistribuição de ocorrência"),
    OCCURRENCE_FORWARDED("Reencaminhamento de ocorrência"),
    ASSIGNMENT_ACCEPTED("Aceitação de ocorrência pela entidade"),
    ASSIGNMENT_REFUSED("Recusa de ocorrência pela entidade");

    private final String label;

    AuditAction(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
