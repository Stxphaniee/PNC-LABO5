package com.server.app.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UpdatePasswordRequest {
    @NotBlank(message = "La contraseña antigua es obligatoria")
    private String oldpassword;

    @NotBlank(message = "La nueva contraseña es obligatoria")
    private String newpassword;

    @NotBlank(message = "La confirmación de la contraseña es obligatoria")
    private String confirmpassword;
}
