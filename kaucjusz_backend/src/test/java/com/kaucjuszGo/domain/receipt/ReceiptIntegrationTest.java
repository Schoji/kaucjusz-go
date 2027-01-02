package com.kaucjuszGo.domain.receipt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.jayway.jsonpath.JsonPath;
import com.kaucjuszGo.IntegrationTest;

/** Full path of a receipt: upload, barcode reading, rules, points and duplicate protection. */
class ReceiptIntegrationTest extends IntegrationTest {

    private static final Set<String> PENDING = Set.of("OCZEKUJACY", "PRZETWARZANY");

    private String token;

    @Autowired
    private ReceiptImageCleanupJob cleanupJob;

    @Autowired
    private ReceiptImageStorage imageStorage;

    @BeforeEach
    void setUp() throws Exception {
        token = registerUser("Paragon", "zachodniopomorskie");
    }

    /** Lidl code: "2010", non-deposit amount, "2", deposit amount, receipt number. */
    private static String lidlBarcode(int grosze) {
        long number = ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L);
        return "201000002%05d%010d".formatted(grosze, number);
    }

    private static byte[] receiptImage(String barcode) throws Exception {
        BufferedImage image = new BufferedImage(1000, 1400, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, 1000, 1400);
        if (barcode != null) {
            graphics.drawImage(MatrixToImageWriter.toBufferedImage(
                    new MultiFormatWriter().encode(barcode, BarcodeFormat.CODE_128, 800, 260)), 100, 500, null);
        }
        graphics.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private void ocrReturns(String shop, String amount, LocalDate date) {
        String text = "%s\nKupon kaucyjny\nData: %s\nSUMA %s PLN".formatted(
                shop, date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")), amount);
        when(ocrEngine.recognizeFullText(any())).thenReturn(Optional.of(text));
        when(ocrEngine.recognizeText(any())).thenReturn(Optional.of(amount));
    }

    private String scan(byte[] image) throws Exception {
        String accepted = mockMvc.perform(multipart("/api/receipts")
                .file(new MockMultipartFile("image", "receipt.png", "image/png", image))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(accepted, "$.id");

        for (int i = 0; i < 100; i++) {
            String body = mockMvc.perform(as(token, get("/api/receipts/" + id))).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            if (!PENDING.contains(JsonPath.<String>read(body, "$.status"))) {
                return body;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Receipt was not processed in 10 s");
    }

    @Test
    void readableReceiptGivesPointsOnlyOnce() throws Exception {
        ocrReturns("LIDL", "7,50", LocalDate.now());
        byte[] image = receiptImage(lidlBarcode(750));

        String first = scan(image);
        assertEquals("ZAAKCEPTOWANY", JsonPath.read(first, "$.status"));
        assertEquals(150, JsonPath.<Integer>read(first, "$.pointsAwarded"));

        String second = scan(image);
        assertEquals("ODRZUCONY", JsonPath.read(second, "$.status"));
        assertEquals("DUPLICATE_RECEIPT", JsonPath.read(second, "$.rejectionReason"));

        mockMvc.perform(as(token, get("/api/points/balance")))
                .andExpect(jsonPath("$.currentPoints").value(150));
        mockMvc.perform(as(token, get("/api/points/transactions")))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    /** Kaufland code has no amount in it, so the amount comes only from OCR. */
    private static String kauflandBarcode() {
        long number = ThreadLocalRandom.current().nextLong(10_000_000_000_000L, 99_999_999_999_999L);
        return "96704849041840" + number;
    }

    @Test
    void betterPhotoAfterUnreadableAmountGivesPoints() throws Exception {
        byte[] image = receiptImage(kauflandBarcode());
        when(ocrEngine.recognizeFullText(any())).thenReturn(Optional.empty());
        when(ocrEngine.recognizeText(any())).thenReturn(Optional.empty());
        String blurred = scan(image);
        assertEquals("DO_WERYFIKACJI", JsonPath.read(blurred, "$.status"));

        ocrReturns("KAUFLAND", "7,50", LocalDate.now());
        String sharp = scan(image);

        assertEquals("ZAAKCEPTOWANY", JsonPath.read(sharp, "$.status"), sharp);
        assertEquals(150, JsonPath.<Integer>read(sharp, "$.pointsAwarded"));
        String third = scan(image);
        assertEquals("DUPLICATE_RECEIPT", JsonPath.read(third, "$.rejectionReason"));
        mockMvc.perform(as(token, get("/api/points/balance")))
                .andExpect(jsonPath("$.currentPoints").value(150));
    }

    @Test
    void betterPhotoAfterMisreadAmountGivesPoints() throws Exception {
        byte[] image = receiptImage(lidlBarcode(750));
        ocrReturns("LIDL", "1,50", LocalDate.now());
        assertEquals("DO_WERYFIKACJI", JsonPath.read(scan(image), "$.status"));

        ocrReturns("LIDL", "7,50", LocalDate.now());
        String sharp = scan(image);

        assertEquals("ZAAKCEPTOWANY", JsonPath.read(sharp, "$.status"), sharp);
        assertEquals(150, JsonPath.<Integer>read(sharp, "$.pointsAwarded"));
    }

    @Test
    void receiptWaitingForVerificationStaysBlockedForOtherUsers() throws Exception {
        byte[] image = receiptImage(lidlBarcode(750));
        ocrReturns("LIDL", "1,50", LocalDate.now());
        scan(image);

        token = registerUser("Obcy", "zachodniopomorskie");
        ocrReturns("LIDL", "7,50", LocalDate.now());

        assertEquals("DUPLICATE_RECEIPT", JsonPath.read(scan(image), "$.rejectionReason"));
    }

    @Test
    void suspiciousReceiptsWaitForVerificationWithoutPoints() throws Exception {
        ocrReturns("LIDL", "160,00", LocalDate.now());
        String overLimit = scan(receiptImage(lidlBarcode(16000)));
        ocrReturns("LIDL", "5,00", LocalDate.now().minusDays(150));
        String tooOld = scan(receiptImage(lidlBarcode(500)));
        ocrReturns("BIEDRONKA", "5,00", LocalDate.now());
        String otherShop = scan(receiptImage(lidlBarcode(500)));

        for (String result : new String[] { overLimit, tooOld, otherShop }) {
            assertEquals("DO_WERYFIKACJI", JsonPath.read(result, "$.status"));
        }
        mockMvc.perform(as(token, get("/api/points/balance")))
                .andExpect(jsonPath("$.currentPoints").value(0));
    }

    @Test
    void receiptWithoutBarcodeIsRejected() throws Exception {
        when(ocrEngine.recognizeFullText(any())).thenReturn(Optional.empty());
        when(ocrEngine.recognizeText(any())).thenReturn(Optional.empty());

        String result = scan(receiptImage(null));

        assertEquals("ODRZUCONY", JsonPath.read(result, "$.status"));
        assertEquals("UNREADABLE_BARCODE", JsonPath.read(result, "$.rejectionReason"));
    }

    @Test
    void fileThatIsNotAnImageIsRejected() throws Exception {
        mockMvc.perform(multipart("/api/receipts")
                .file(new MockMultipartFile("image", "receipt.png", "image/png", "to nie jest zdjecie".getBytes()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RECEIPT_IMAGE"));
    }

    @Test
    void scanOfAnotherUserIsNotVisible() throws Exception {
        ocrReturns("LIDL", "7,50", LocalDate.now());
        String id = JsonPath.read(scan(receiptImage(lidlBarcode(750))), "$.id");
        String other = registerUser("Obcy", "zachodniopomorskie");

        mockMvc.perform(as(other, get("/api/receipts/" + id))).andExpect(status().isNotFound());
    }

    @Test
    void imagesOlderThanHundredDaysAreDeleted() throws Exception {
        ocrReturns("LIDL", "7,50", LocalDate.now());
        String oldScan = JsonPath.read(scan(receiptImage(lidlBarcode(750))), "$.id");
        String recentScan = JsonPath.read(scan(receiptImage(lidlBarcode(750))), "$.id");
        String oldImage = imagePath(oldScan);
        String recentImage = imagePath(recentScan);
        setAgeInDays(oldScan, 101);
        setAgeInDays(recentScan, 99);

        cleanupJob.cleanupExpiredImages();

        assertNull(imagePath(oldScan));
        assertFalse(imageStorage.deleteIfExists(oldImage), "the old file should already be gone");
        assertEquals(recentImage, imagePath(recentScan));
        try (var file = imageStorage.open(recentImage)) {
            assertNotNull(file);
        }
        mockMvc.perform(as(token, get("/api/receipts/" + oldScan))).andExpect(status().isOk())
                .andExpect(jsonPath("$.pointsAwarded").value(150));
    }

    private String imagePath(String scanId) {
        return jdbc.queryForObject("SELECT image_path FROM receipt_scans WHERE id = ?", String.class,
                UUID.fromString(scanId));
    }

    private void setAgeInDays(String scanId, int days) {
        jdbc.update("UPDATE receipt_scans SET scanned_at = now() - make_interval(days => ?) WHERE id = ?", days,
                UUID.fromString(scanId));
    }
}
