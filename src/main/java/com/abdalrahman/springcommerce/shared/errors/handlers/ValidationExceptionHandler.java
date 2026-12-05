package com.abdalrahman.springcommerce.shared.errors.handlers;

import com.abdalrahman.springcommerce.shared.errors.exceptions.InvalidSortPropertyException;
import com.abdalrahman.springcommerce.shared.errors.models.ErrorResponse;
import com.abdalrahman.springcommerce.shared.errors.models.GenericResponse;
import com.abdalrahman.springcommerce.shared.utils.enums.SortDirection;
import com.abdalrahman.springcommerce.shared.utils.time.TimeHelper;
import jakarta.validation.ConstraintViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static com.abdalrahman.springcommerce.shared.utils.time.TimeHelper.currentTimeStamp;

import java.util.List;

@RestControllerAdvice
public class ValidationExceptionHandler {

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public GenericResponse<List<ErrorResponse>> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        List<ErrorResponse> errors = e.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new ErrorResponse(error.getField(), error.getDefaultMessage()))
                .toList();

        return new GenericResponse<>(1001, currentTimeStamp(), errors);
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(ConstraintViolationException.class)
    public GenericResponse<List<ErrorResponse>> handleConstraintViolationException(ConstraintViolationException e) {
        List<ErrorResponse> errors = e.getConstraintViolations()
                .stream()
                .map(v -> new ErrorResponse(v.getPropertyPath().toString(), v.getMessage()))
                .toList();

        return new GenericResponse<>(1002, currentTimeStamp(), errors);
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(SortDirection.SortDirectionException.class)
    public GenericResponse<ErrorResponse> handleSortDirectionException(SortDirection.SortDirectionException e) {
        return new GenericResponse<>(
                SortDirection.SortDirectionException.CODE,
                e.getCurrentTimeStamp(),
                new ErrorResponse(SortDirection.SortDirectionException.MESSAGE, e.getDescription())
        );
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public GenericResponse<ErrorResponse> handleHttpMessageNotReadable(HttpMessageNotReadableException e) {
        return new GenericResponse<>(
                1005,
                TimeHelper.currentTimeStamp(),
                new ErrorResponse("MalformedJsonError", "Invalid request body or enum value")
        );
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler({PropertyReferenceException.class, InvalidSortPropertyException.class})
    public GenericResponse<ErrorResponse> handleInvalidSortPropertyExceptions(RuntimeException e) {
        return new GenericResponse<>(
                1006,
                TimeHelper.currentTimeStamp(),
                new ErrorResponse("InvalidSortPropertyError", e.getMessage())
        );
    }
}
