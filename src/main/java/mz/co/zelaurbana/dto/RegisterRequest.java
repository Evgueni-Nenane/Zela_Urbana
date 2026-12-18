package mz.co.zelaurbana.dto;

/**
 * Dados públicos de criação de conta de cidadão. O perfil é sempre atribuído
 * pelo servidor (CIDADAO) e a conta fica sem entidade responsável associada.
 */
public record RegisterRequest(
        String name,
        String lastname,
        String email,
        String contact,
        String password) {
}
