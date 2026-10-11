package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Software installed in a computer lab (RF027, RN014): name, download URL, license type, purpose
 * and the subjects that use it. The rules that depend only on the software are kept here (D24).
 */
@Entity
@Table(name = "spaces_installed_software")
public class InstalledSoftware {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "computer_lab_id", nullable = false, updatable = false)
    private ComputerLab computerLab;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "download_url", nullable = false, length = 500)
    private String downloadUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "license_type", nullable = false, length = 20)
    private LicenseType licenseType;

    @Column(nullable = false, length = 500)
    private String purpose;

    @Column(name = "installed_at", nullable = false, updatable = false)
    private Instant installedAt;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "spaces_installed_software_subject",
            joinColumns = @JoinColumn(name = "software_id"))
    @Column(name = "subject_name", nullable = false, length = 150)
    @OrderBy
    private List<String> subjects = new ArrayList<>();

    protected InstalledSoftware() {
    }

    public static InstalledSoftware create(ComputerLab computerLab, String name, String downloadUrl,
                                           LicenseType licenseType, String purpose, List<String> subjects,
                                           Instant installedAt) {
        if (computerLab == null) {
            throw new BusinessRuleException("computerLabId", "O laboratório de informática é obrigatório.");
        }
        InstalledSoftware software = new InstalledSoftware();
        software.computerLab = computerLab;
        software.installedAt = installedAt;
        software.fill(name, downloadUrl, licenseType, purpose, subjects);
        return software;
    }

    /** The lab and the installation date do not change. */
    public void update(String name, String downloadUrl, LicenseType licenseType, String purpose,
                       List<String> subjects) {
        fill(name, downloadUrl, licenseType, purpose, subjects);
    }

    /** Validates everything first, so a refused change leaves the old data untouched. */
    private void fill(String name, String downloadUrl, LicenseType licenseType, String purpose,
                      List<String> subjects) {
        String validName = required(name, "name", "O nome do software é obrigatório.", 150);
        String validUrl = url(downloadUrl);
        if (licenseType == null) {                                   // RN014
            throw new BusinessRuleException("licenseType",
                    "O tipo do software é obrigatório (Proprietário ou Software Livre).");
        }
        String validPurpose = required(purpose, "purpose", "O objetivo do software é obrigatório.", 500);
        List<String> validSubjects = normalizeSubjects(subjects);

        this.name = validName;
        this.downloadUrl = validUrl;
        this.licenseType = licenseType;
        this.purpose = validPurpose;
        this.subjects.clear();
        this.subjects.addAll(validSubjects);
    }

    private static String required(String value, String field, String message, int max) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException(field, message);
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new BusinessRuleException(field, "Máximo de " + max + " caracteres.");
        }
        return trimmed;
    }

    private static String url(String value) {
        String trimmed = required(value, "downloadUrl", "A URL de download é obrigatória.", 500);
        String message = "Informe uma URL de download válida (http ou https).";
        try {
            URI uri = new URI(trimmed);
            String scheme = uri.getScheme();
            boolean web = scheme != null
                    && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"));
            if (!web || uri.getHost() == null) {
                throw new BusinessRuleException("downloadUrl", message);
            }
        } catch (URISyntaxException e) {
            throw new BusinessRuleException("downloadUrl", message);
        }
        return trimmed;
    }

    /** Trims, drops blanks and repeated names (ignoring case), keeping the first spelling. */
    private static List<String> normalizeSubjects(List<String> subjects) {
        Map<String, String> unique = new LinkedHashMap<>();
        if (subjects != null) {
            for (String subject : subjects) {
                if (subject == null || subject.isBlank()) {
                    continue;
                }
                String trimmed = subject.trim();
                if (trimmed.length() > 150) {
                    throw new BusinessRuleException("subjects",
                            "Cada disciplina deve ter no máximo 150 caracteres.");
                }
                unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
            }
        }
        return new ArrayList<>(unique.values());
    }

    public UUID getId() { return id; }
    public ComputerLab getComputerLab() { return computerLab; }
    public String getName() { return name; }
    public String getDownloadUrl() { return downloadUrl; }
    public LicenseType getLicenseType() { return licenseType; }
    public String getPurpose() { return purpose; }
    public Instant getInstalledAt() { return installedAt; }
    public List<String> getSubjects() { return List.copyOf(subjects); }
}
