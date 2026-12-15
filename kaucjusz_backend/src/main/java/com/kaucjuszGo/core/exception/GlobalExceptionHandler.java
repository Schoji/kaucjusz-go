package com.kaucjuszGo.core.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InsufficientPointsException.class)
    public ProblemDetail handleInsufficientPoints(InsufficientPointsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Insufficient points");
        problem.setProperty("code", "INSUFFICIENT_POINTS");
        return problem;
    }

    @ExceptionHandler(DuplicatePointsAwardException.class)
    public ProblemDetail handleDuplicatePointsAward(DuplicatePointsAwardException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Duplicate point operation");
        problem.setProperty("code", "DUPLICATE_POINTS_OPERATION");
        return problem;
    }

    @ExceptionHandler(InvalidPointOperationException.class)
    public ProblemDetail handleInvalidPointOperation(InvalidPointOperationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid point operation");
        problem.setProperty("code", "INVALID_POINT_OPERATION");
        return problem;
    }

    @ExceptionHandler(UserNotRegisteredException.class)
    public ProblemDetail handleUserNotRegistered(UserNotRegisteredException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("User not registered");
        problem.setProperty("code", "USER_NOT_REGISTERED");
        return problem;
    }

    @ExceptionHandler(UserAlreadyRegisteredException.class)
    public ProblemDetail handleUserAlreadyExists(UserAlreadyRegisteredException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("User already exists");
        problem.setProperty("code", "USER_ALREADY_EXISTS");
        return problem;
    }

    @ExceptionHandler(DuplicateReceiptException.class)
    public ProblemDetail handleDuplicateReceipt(DuplicateReceiptException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Receipt already used");
        problem.setProperty("code", "DUPLICATE_RECEIPT");
        return problem;
    }

    @ExceptionHandler(InvalidReceiptImageException.class)
    public ProblemDetail handleInvalidReceiptImage(InvalidReceiptImageException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid receipt image");
        problem.setProperty("code", "INVALID_RECEIPT_IMAGE");
        return problem;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONTENT_TOO_LARGE,
                "Uploaded receipt image exceeds the maximum allowed size"
        );
        problem.setTitle("File too large");
        problem.setProperty("code", "FILE_TOO_LARGE");
        return problem;
    }

    @ExceptionHandler(ReceiptNotFoundException.class)
    public ProblemDetail handleReceiptNotFound(ReceiptNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Receipt scan not found");
        problem.setProperty("code", "RECEIPT_NOT_FOUND");
        return problem;
    }
}