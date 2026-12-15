package com.kaucjuszGo.domain.receipt;

import java.io.IOException;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.kaucjuszGo.core.exception.InvalidReceiptImageException;
import com.kaucjuszGo.core.exception.ReceiptNotFoundException;
import com.kaucjuszGo.domain.machines.dto.PageResponseDto;
import com.kaucjuszGo.domain.receipt.dto.ReceiptScanResponseDto;
import com.kaucjuszGo.domain.user.UserEntity;
import com.kaucjuszGo.domain.user.UserService;
import com.kaucjuszGo.util.LocationUtils;

@Service
public class ReceiptUploadService {

    private static final Logger log = LoggerFactory.getLogger(ReceiptUploadService.class);
    private static final int MAX_CLIENT_LOG_FIELD_LENGTH = 128;

    private final UserService userService;
    private final ReceiptRepository receiptRepository;
    private final ReceiptImageStorage imageStorage;
    private final ReceiptScannerProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    ReceiptUploadService(
            UserService userService,
            ReceiptRepository receiptRepository,
            ReceiptImageStorage imageStorage,
            ReceiptScannerProperties properties,
            ApplicationEventPublisher eventPublisher
    ) {
        this(userService, receiptRepository, imageStorage, properties, eventPublisher, Clock.systemUTC());
    }

    @Autowired
    public ReceiptUploadService(
            UserService userService,
            ReceiptRepository receiptRepository,
            ReceiptImageStorage imageStorage,
            ReceiptScannerProperties properties,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.userService = Objects.requireNonNull(userService, "userService must not be null");
        this.receiptRepository = Objects.requireNonNull(receiptRepository, "receiptRepository must not be null");
        this.imageStorage = Objects.requireNonNull(imageStorage, "imageStorage must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Transactional
    public ReceiptEntity uploadReceipt(
            MultipartFile image,
            Double latitude,
            Double longitude,
            String clientBarcode,
            String clientAmount
    ) {
        validateImagePreconditions(image);
        validateCoordinates(latitude, longitude);

        UserEntity currentUser = userService.getCurrentUser();

        ReceiptEntity entity = new ReceiptEntity();
        entity.setUser(currentUser);
        entity.setScanType(ScanType.OCR_SCAN);
        entity.setStatus(ReceiptScanStatus.OCZEKUJACY);
        entity.setScannedAt(clock.instant());
        if (latitude != null && longitude != null) {
            entity.setScanLocation(LocationUtils.createPoint(latitude, longitude));
        }

        ReceiptEntity saved = receiptRepository.saveAndFlush(entity);
        UUID scanId = saved.getId();

        String relativePath = imageStorage.store(scanId, image);
        boolean rollbackHookRegistered = registerRollbackFileCleanup(scanId, relativePath);

        try {
            saved.setImagePath(relativePath);
            saved = receiptRepository.saveAndFlush(saved);

            logUntrustedClientHints(scanId, clientBarcode, clientAmount);
            eventPublisher.publishEvent(new ReceiptScanUploadedEvent(scanId));
            return saved;
        } catch (RuntimeException | Error ex) {
            if (!rollbackHookRegistered) {
                deleteStoredImageQuietly(scanId, relativePath);
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public ReceiptScanResponseDto getCurrentUserScan(UUID scanId) {
        Objects.requireNonNull(scanId, "scanId must not be null");
        UserEntity currentUser = userService.getCurrentUser();

        ReceiptEntity entity = receiptRepository.findByIdAndUser_Id(scanId, currentUser.getId())
                .orElseThrow(() -> new ReceiptNotFoundException("Receipt scan not found: " + scanId));

        return ReceiptScanResponseDto.from(entity);
    }

    @Transactional(readOnly = true)
    public PageResponseDto<ReceiptScanResponseDto> getCurrentUserScans(Pageable pageable) {
        Sort scanSort = Sort.by(
                Sort.Order.desc(ReceiptEntity::getScannedAt),
                Sort.Order.desc(ReceiptEntity::getId)
        );
        Pageable sortedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), scanSort);

        UserEntity currentUser = userService.getCurrentUser();
        Page<ReceiptEntity> scans = receiptRepository.findByUser_Id(currentUser.getId(), sortedPageable);
        Page<ReceiptScanResponseDto> mapped = scans.map(ReceiptScanResponseDto::from);

        return PageResponseDto.from(mapped);
    }

    private void validateImagePreconditions(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new InvalidReceiptImageException("Receipt image file must not be empty");
        }
        int maxBytes = properties.getMaxUploadSizeBytes();
        if (image.getSize() > maxBytes) {
            throw new InvalidReceiptImageException(
                    "Receipt image exceeds maximum allowed size of " + maxBytes + " bytes"
            );
        }
    }

    private void validateCoordinates(Double latitude, Double longitude) {
        if ((latitude == null) != (longitude == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both latitude and longitude must be provided together"
            );
        }
        if (latitude == null) {
            return;
        }
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0
                || !Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid latitude or longitude coordinates"
            );
        }
    }

    private boolean registerRollbackFileCleanup(UUID scanId, String relativePath) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return false;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteStoredImageQuietly(scanId, relativePath);
                }
            }
        });
        return true;
    }

    private void deleteStoredImageQuietly(UUID scanId, String relativePath) {
        try {
            imageStorage.deleteIfExists(relativePath);
        } catch (IOException | RuntimeException e) {
            log.warn("Failed to delete orphaned receipt image [scanId={}, path={}]", scanId, relativePath, e);
        }
    }

    private void logUntrustedClientHints(UUID scanId, String clientBarcode, String clientAmount) {
        String sanitizedBarcode = sanitizeForLog(clientBarcode);
        String sanitizedAmount = sanitizeForLog(clientAmount);
        if (sanitizedBarcode != null || sanitizedAmount != null) {
            log.info(
                    "Received untrusted client receipt hints [scanId={}, clientBarcode={}, clientAmount={}]",
                    scanId,
                    sanitizedBarcode,
                    sanitizedAmount
            );
        }
    }

    private static String sanitizeForLog(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replaceAll("[\\r\\n\\t\\p{Cntrl}]+", " ").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        if (cleaned.length() > MAX_CLIENT_LOG_FIELD_LENGTH) {
            return cleaned.substring(0, MAX_CLIENT_LOG_FIELD_LENGTH);
        }
        return cleaned;
    }
}
