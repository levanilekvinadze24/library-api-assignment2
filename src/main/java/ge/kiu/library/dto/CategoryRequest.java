package ge.kiu.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(

        @NotBlank(message = "{validation.category.name.required}")
        @Size(min = 2, max = 50, message = "{validation.category.name.size}")
        String name,

        @Size(max = 255, message = "{validation.category.description.size}")
        String description
) {
}
