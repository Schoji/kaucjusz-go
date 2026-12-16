package com.kaucjuszGo.domain.receipt;

import java.io.InputStream;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.kaucjuszGo.domain.receipt.hash.ReceiptHasher;
import com.kaucjuszGo.domain.receipt.hash.ReceiptHasher.DualHashResult;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptItemParser;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.parser.ReceiptParser;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;
import com.kaucjuszGo.domain.receipt.reader.ReceiptReader;
import com.kaucjuszGo.domain.receipt.rule.ReceiptRule;
import com.kaucjuszGo.domain.receipt.rule.ReceiptRuleResult;
import com.kaucjuszGo.domain.receipt.scoring.ReceiptConfidenceScorer;
import com.kaucjuszGo.domain.receipt.scoring.ReceiptConfidenceScorer.ConfidenceScoreResult;

@Service
public class ReceiptAiAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(ReceiptAiAnalyzer.class);

    private final ReceiptReader receiptReader;
    private final List<ReceiptParser> receiptParsers;
    private final List<ReceiptRule> receiptRules;
    private final ReceiptHasher receiptHasher;
    private final ReceiptConfidenceScorer confidenceScorer;
    private final ReceiptScannerProperties properties;

    public ReceiptAiAnalyzer(
            ReceiptReader receiptReader,
            List<ReceiptParser> receiptParsers,
            List<ReceiptRule> receiptRules,
            ReceiptHasher receiptHasher,
            ReceiptScannerProperties properties
    ) {
        this(receiptReader, receiptParsers, receiptRules, receiptHasher,
                new ReceiptConfidenceScorer(properties), properties);
    }

    @Autowired
    public ReceiptAiAnalyzer(
            ReceiptReader receiptReader,
            List<ReceiptParser> receiptParsers,
            List<ReceiptRule> receiptRules,
            ReceiptHasher receiptHasher,
            ReceiptConfidenceScorer confidenceScorer,
            ReceiptScannerProperties properties
    ) {
        this.receiptReader = receiptReader;
        this.receiptParsers = receiptParsers;
        this.receiptRules = receiptRules;
        this.receiptHasher = receiptHasher;
        this.confidenceScorer = confidenceScorer;
        this.properties = properties;
    }

    public record ReceiptAnalysisResult(
            RawReceiptExtraction extraction,
            ParsedReceipt parsedReceipt,
            DualHashResult hashes,
            List<ReceiptRuleResult> ruleResults,
            ConfidenceScoreResult confidenceScore
    ) {
        public ReceiptAnalysisResult {
            ruleResults = ruleResults == null ? List.of() : List.copyOf(ruleResults);
        }
    }

    public ReceiptAnalysisResult analyze(InputStream imageStream) {
        RawReceiptExtraction extraction = receiptReader.extract(imageStream);

        ReceiptParser matchingParser = receiptParsers.stream()
                .filter(parser -> parser.supports(extraction))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No matching ReceiptParser configured"));

        ParsedReceipt parsedWithMetadata = matchingParser.parse(extraction)
                .mergeMetadata(
                        extraction.printedDate(),
                        extraction.validUntilDate(),
                        extraction.machineId(),
                        extraction.storeId(),
                        extraction.voucherNumber()
                );
        Integer verifiedItemsCount = resolveVerifiedItemsCount(extraction, parsedWithMetadata);
        ParsedReceipt parsed = parsedWithMetadata.withItems(extraction.items(), verifiedItemsCount);

        List<ReceiptRuleResult> ruleResults = receiptRules.stream()
                .map(rule -> rule.evaluate(extraction, parsed))
                .toList();

        for (ReceiptRuleResult result : ruleResults) {
            if (!result.passed()) {
                log.info("Receipt rule flagged [rule={}, reason={}, shadowMode={}]: {}",
                        result.ruleName(), result.reasonCode(), properties.isShadowMode(), result.details());
            }
        }

        ConfidenceScoreResult scoreResult = confidenceScorer.evaluate(extraction, parsed, ruleResults);

        ParsedReceipt finalReceipt = parsed;
        if (!properties.isShadowMode() && scoreResult.recommendedStatus() != parsed.status()) {
            finalReceipt = parsed.withStatus(scoreResult.recommendedStatus());
        }

        DualHashResult hashes = receiptHasher.computeHashes(finalReceipt);

        return new ReceiptAnalysisResult(extraction, finalReceipt, hashes, ruleResults, scoreResult);
    }

    private Integer resolveVerifiedItemsCount(RawReceiptExtraction extraction, ParsedReceipt parsed) {
        Integer totalGrosze = parsed.totalAmountGrosze();
        if (totalGrosze == null || extraction == null) {
            return null;
        }
        int maxDiff = properties.getMaxOcrAmountDiffGrosze();

        // Priorytet: wiersz podsumowania (np. "3 24,00zl", "258 125.50") potwierdzony zgodnoscia kwoty,
        // bo uwzglednia rowniez pozycje bezkaucyjne 0,00 zl pominiete przez OCR
        if (extraction.printedTotalItemsCount() != null
                && extraction.printedTotalItemsCount() > 0
                && extraction.printedSummaryAmountGrosze() != null
                && Math.abs(extraction.printedSummaryAmountGrosze() - totalGrosze) <= maxDiff) {
            return extraction.printedTotalItemsCount();
        }

        if (extraction.hasItems() && Math.abs(extraction.itemsSumGrosze() - totalGrosze) <= maxDiff) {
            boolean allConsistent = extraction.items().stream()
                    .allMatch(ReceiptItemParser::isQuantityConsistentWithAmount);
            if (allConsistent) {
                return extraction.items().stream().mapToInt(ReceiptLineItem::quantity).sum();
            }
        }
        return null;
    }
}
