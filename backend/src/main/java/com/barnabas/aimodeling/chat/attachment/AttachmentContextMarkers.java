package com.barnabas.aimodeling.chat.attachment;

public final class AttachmentContextMarkers {

    public static final String HEADER =
        "The user has attached the following file(s). Their text content is included verbatim below.\n\n";

    public static final String HEADER_PREFIX =
        "The user has attached the following file(s)";

    public static final String USER_MARKER = "\nUser message:\n";

    public static final String FILE_BEGIN_PREFIX = "--- BEGIN FILE: ";

    public static final String FILE_END_PREFIX = "--- END FILE: ";

    public static final String FILE_MARKER_SUFFIX = " ---";

    public static final String ELIDED_PREFIX = "[The text of earlier attached file(s)";

    private AttachmentContextMarkers() {
    }
}
