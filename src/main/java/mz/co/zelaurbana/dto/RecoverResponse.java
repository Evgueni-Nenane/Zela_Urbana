package mz.co.zelaurbana.dto;

public record RecoverResponse(
        String email
) {

    public static RecoverResponse from(String email) {
        return new RecoverResponse(email);
    }
}
