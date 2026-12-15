package com.kaucjuszGo.domain.receipt;

import java.net.URI;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.kaucjuszGo.domain.machines.dto.PageResponseDto;
import com.kaucjuszGo.domain.receipt.dto.ReceiptScanResponseDto;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {

    private final ReceiptUploadService receiptUploadService;

    public ReceiptController(ReceiptUploadService receiptUploadService) {
        this.receiptUploadService = receiptUploadService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReceiptScanResponseDto> uploadReceipt(
            @RequestPart("image") MultipartFile image,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) String clientBarcode,
            @RequestParam(required = false) String clientAmount
    ) {
        ReceiptEntity saved = receiptUploadService.uploadReceipt(
                image,
                latitude,
                longitude,
                clientBarcode,
                clientAmount
        );
        ReceiptScanResponseDto response = ReceiptScanResponseDto.from(saved);
        return ResponseEntity.accepted()
                .location(URI.create("/api/receipts/" + saved.getId()))
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReceiptScanResponseDto> getReceiptScan(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(receiptUploadService.getCurrentUserScan(id));
    }

    @GetMapping
    public ResponseEntity<PageResponseDto<ReceiptScanResponseDto>> getCurrentUserReceiptScans(
            @ParameterObject @PageableDefault(page = 0, size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(receiptUploadService.getCurrentUserScans(pageable));
    }
}
