package com.clubhub.controller;

import com.clubhub.entities.Club;
import com.clubhub.entities.Picture;
import com.clubhub.entities.PictureOwner;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.PictureRepository;
import com.clubhub.security.ClubHubPrincipal;
import com.clubhub.security.ClubPermissions;
import com.clubhub.service.PictureService;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.concurrent.TimeUnit;

/**
 * Profile photos and club icons: showing them, and uploading or removing them. A student changes only their own
 * photo, and a club's officers (or the administrator) change its icon.
 */
@Controller
public class PictureController {

    private final PictureService pictureService;

    private final PictureRepository pictureRepository;

    private final ClubRepository clubRepository;

    private final ClubPermissions clubPermissions;

    public PictureController(PictureService pictureService, PictureRepository pictureRepository,
            ClubRepository clubRepository, ClubPermissions clubPermissions) {
        this.pictureService = pictureService;
        this.pictureRepository = pictureRepository;
        this.clubRepository = clubRepository;
        this.clubPermissions = clubPermissions;
    }

    /**
     * A student's profile photo.
     *
     * @param id the student's database ID
     * @return the image, or 404 when there isn't one
     */
    @GetMapping("/pictures/students/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> studentPicture(@PathVariable Long id) {
        return picture(PictureOwner.STUDENT, id);
    }

    /**
     * A club's icon.
     *
     * @param id the club's ID
     * @return the image, or 404 when there isn't one
     */
    @GetMapping("/pictures/clubs/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> clubPicture(@PathVariable Long id) {
        return picture(PictureOwner.CLUB, id);
    }

    /**
     * Uploads the signed-in student's profile photo.
     *
     * @param file               the picture
     * @param principal          the signed-in student
     * @param redirectAttributes the result message for the profile page
     * @return a redirect to the student's profile
     */
    @PostMapping("/profile/picture")
    public String uploadStudentPicture(@RequestParam(required = false) MultipartFile file,
            @AuthenticationPrincipal ClubHubPrincipal principal, RedirectAttributes redirectAttributes) {
        Long studentId = requireStudent(principal);
        String error = pictureService.save(PictureOwner.STUDENT, studentId, file);
        redirectAttributes.addFlashAttribute(error == null ? "pictureSuccess" : "pictureError",
                error == null ? "Profile picture updated." : error);
        return "redirect:/students/" + studentId;
    }

    /**
     * Removes the signed-in student's profile photo, so their initials show again.
     *
     * @param principal          the signed-in student
     * @param redirectAttributes the result message for the profile page
     * @return a redirect to the student's profile
     */
    @PostMapping("/profile/picture/remove")
    public String removeStudentPicture(@AuthenticationPrincipal ClubHubPrincipal principal,
            RedirectAttributes redirectAttributes) {
        Long studentId = requireStudent(principal);
        pictureService.remove(PictureOwner.STUDENT, studentId);
        redirectAttributes.addFlashAttribute("pictureSuccess", "Profile picture removed.");
        return "redirect:/students/" + studentId;
    }

    /**
     * Uploads a club's icon. Officers and the administrator only, the same rule as managing members.
     *
     * @param clubID             the club
     * @param file               the picture
     * @param principal          the signed-in user
     * @param redirectAttributes the result message for the club page
     * @return a redirect to the club page
     */
    @PostMapping("/clubs/{clubID}/picture")
    public String uploadClubPicture(@PathVariable Long clubID, @RequestParam(required = false) MultipartFile file,
            @AuthenticationPrincipal ClubHubPrincipal principal, RedirectAttributes redirectAttributes) {
        requireClubManager(clubID, principal);
        String error = pictureService.save(PictureOwner.CLUB, clubID, file);
        redirectAttributes.addFlashAttribute(error == null ? "pictureSuccess" : "pictureError",
                error == null ? "Club picture updated." : error);
        return "redirect:/clubs/" + clubID;
    }

    /**
     * Removes a club's icon, so its first letter shows again.
     *
     * @param clubID             the club
     * @param principal          the signed-in user
     * @param redirectAttributes the result message for the club page
     * @return a redirect to the club page
     */
    @PostMapping("/clubs/{clubID}/picture/remove")
    public String removeClubPicture(@PathVariable Long clubID, @AuthenticationPrincipal ClubHubPrincipal principal,
            RedirectAttributes redirectAttributes) {
        requireClubManager(clubID, principal);
        pictureService.remove(PictureOwner.CLUB, clubID);
        redirectAttributes.addFlashAttribute("pictureSuccess", "Club picture removed.");
        return "redirect:/clubs/" + clubID;
    }

    private ResponseEntity<byte[]> picture(PictureOwner owner, Long id) {
        Picture picture = pictureRepository.findByOwnerAndOwnerId(owner, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No picture"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(picture.getContentType()))
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
                .header("X-Content-Type-Options", "nosniff")
                .body(picture.getData());
    }

    /**
     * The signed-in student's ID. The administrator has no profile, so they get a 403.
     *
     * @param principal the signed-in user
     * @return the student's database ID
     */
    private Long requireStudent(ClubHubPrincipal principal) {
        if (principal == null || principal.getStudentId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only students have a profile picture");
        }
        return principal.getStudentId();
    }

    private void requireClubManager(Long clubID, ClubHubPrincipal principal) {
        Club club = clubRepository.findById(clubID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Club not found"));
        clubPermissions.requireManager(club, principal, "Only club officers can change the club's picture");
    }
}
