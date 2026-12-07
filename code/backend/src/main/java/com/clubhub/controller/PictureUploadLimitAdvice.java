package com.clubhub.controller;

import com.clubhub.security.ClubHubPrincipal;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.support.RequestContextUtils;

// A file over spring.servlet.multipart.max-file-size (5 MB) is refused while Spring reads the request, before
// PictureController runs, so PictureService can't give its "up to 2 MB" message. Without this the browser shows a
// bare 413 error. This sends the user back to the page they uploaded from with the same message instead.
// It has to be a @ControllerAdvice: the request fails before Spring knows which controller it was for
@ControllerAdvice
public class PictureUploadLimitAdvice {
    // The same message PictureService gives for a file between 2 and 5 MB
    static final String TOO_BIG = "That picture is too big. Pictures can be up to 2 MB.";

    private static final Pattern CLUB_PICTURE = Pattern.compile("^/clubs/(\\d+)/picture$");

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String pictureTooBig(HttpServletRequest request, @AuthenticationPrincipal ClubHubPrincipal principal) {
        // Shown once on the next page, like the pictureError PictureController adds
        RequestContextUtils.getOutputFlashMap(request).put("pictureError", TOO_BIG);

        // Club picture: back to the club page
        Matcher club = CLUB_PICTURE.matcher(uploadPath(request));
        if (club.matches()) {
            return "redirect:/clubs/" + club.group(1);
        }
        // Profile picture: back to the student's profile, where PictureController sends them too
        if (principal != null && principal.getStudentId() != null) {
            return "redirect:/students/" + principal.getStudentId();
        }
        return "redirect:/";
    }

    // The URL the picture was sent to, e.g. /clubs/7/picture. The file is usually too big already while Spring
    // Security reads the form for its CSRF token, and then Spring Boot hands the request to /error, keeping the
    // original URL in an attribute
    private static String uploadPath(HttpServletRequest request) {
        Object original = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String uri = original != null ? original.toString() : request.getRequestURI();
        return uri.substring(request.getContextPath().length());
    }
}
