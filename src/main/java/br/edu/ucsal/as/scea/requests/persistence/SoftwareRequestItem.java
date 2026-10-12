package br.edu.ucsal.as.scea.requests.persistence;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.UUID;

/** One software requested for installation (RF044, RN014). */
@Entity
@Table(name = "requests_software_request_item")
public class SoftwareRequestItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "software_name", nullable = false, length = 150)
    private String softwareName;

    @Column(name = "download_url", nullable = false, length = 500)
    private String downloadUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "license_type", nullable = false, length = 20)
    private LicenseType licenseType;

    @Column(nullable = false, length = 500)
    private String purpose;

    protected SoftwareRequestItem() {
    }

    public static SoftwareRequestItem create(String softwareName, String downloadUrl,
                                             LicenseType licenseType, String purpose) {
        SoftwareRequestItem item = new SoftwareRequestItem();
        item.softwareName = required(softwareName, "softwareName",
                "O nome do software é obrigatório.", 150);
        item.downloadUrl = url(downloadUrl);
        if (licenseType == null) {
            throw new BusinessRuleException("licenseType",
                    "O tipo do software é obrigatório (Proprietário ou Software Livre).");
        }
        item.licenseType = licenseType;
        item.purpose = required(purpose, "purpose", "O objetivo do software é obrigatório.", 500);
        return item;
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

    public UUID getId() {
        return id;
    }

    public String getSoftwareName() {
        return softwareName;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public LicenseType getLicenseType() {
        return licenseType;
    }

    public String getPurpose() {
        return purpose;
    }
}
