package com.foliopro.accounts.site;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The website details, as the About page shows them and as the admin saves them. An empty value hides the detail.
 * The same shape is read by everyone and written by the admin. registrationOpen is true unless the admin closed registration;
 * a save that leaves it out (null) keeps the stored value.
 */
public record SiteSettings(
        @Size(max = 200) String legalName,
        @Size(max = 200) String registration,
        @Size(max = 40) @Pattern(regexp = "^[0-9+()\\-. ]*$", message = "must hold digits, spaces and + ( ) - . only") String phone,
        @Size(max = 200) @Email String email,
        @Size(max = 500) String address,
        @Size(max = 300) @Pattern(regexp = "^(https?://\\S+)?$", message = "must start with http:// or https://") String website,
        @Size(max = 300) @Pattern(regexp = "^(https?://\\S+)?$", message = "must start with http:// or https://") String androidUrl,
        @Size(max = 300) @Pattern(regexp = "^(https?://\\S+)?$", message = "must start with http:// or https://") String iosUrl,
        Boolean registrationOpen) {
}
