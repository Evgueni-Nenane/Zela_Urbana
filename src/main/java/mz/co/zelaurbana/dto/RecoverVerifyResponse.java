package mz.co.zelaurbana.dto;

public record RecoverVerifyResponse(
        String email,
        String code
) {

    public static RecoverVerifyResponse from(String email, String code) {
        return new RecoverVerifyResponse(email, code);
    }
}
