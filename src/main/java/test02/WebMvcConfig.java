package test02;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import test02.service.ProfilePhotoService;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final ProfilePhotoService profilePhotoService;

    public WebMvcConfig(ProfilePhotoService profilePhotoService) {
        this.profilePhotoService = profilePhotoService;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uploadLocation = profilePhotoService.uploadDirectory().toUri().toString();
        if (!uploadLocation.endsWith("/")) {
            uploadLocation = uploadLocation + "/";
        }

        registry.addResourceHandler("/profile-uploads/**")
                .addResourceLocations(uploadLocation);
    }
}
