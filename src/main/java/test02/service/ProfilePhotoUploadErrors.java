package test02.service;

/**
 * Sentinel {@link IllegalArgumentException#getMessage()} values for profile photo validation.
 */
public final class ProfilePhotoUploadErrors {

    public static final String NO_FILE = "PROFILE_PHOTO_NO_FILE";
    public static final String BAD_TYPE = "PROFILE_PHOTO_BAD_TYPE";
    public static final String DIMENSIONS_TOO_LARGE = "PROFILE_PHOTO_DIMENSIONS_TOO_LARGE";
    public static final String UNREADABLE_IMAGE = "PROFILE_PHOTO_UNREADABLE_IMAGE";
    public static final String FILE_TOO_LARGE = "PROFILE_PHOTO_FILE_TOO_LARGE";

    private ProfilePhotoUploadErrors() {
    }
}
