package mz.co.zelaurbana.dto;

/**
 * Conflito detectado num lote de âmbitos territoriais. O lote é atómico:
 * quando existe pelo menos um conflito nenhum âmbito é gravado.
 */
public record ScopeConflict(
        int index,
        String code,
        String msg,
        ScopeRequest scope) {
}
