package mz.co.zelaurbana.dto;

/**
 * Atualização parcial: campos nulos são ignorados.
 */
public record UpdateCategoryRequest(String name, String description) {
}
