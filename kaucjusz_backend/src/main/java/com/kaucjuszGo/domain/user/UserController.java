package com.kaucjuszGo.domain.user;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kaucjuszGo.domain.user.dto.UpdateUserRequestDto;
import com.kaucjuszGo.domain.user.dto.UserProfileResponseDto;
import com.kaucjuszGo.domain.user.dto.UserRegisterRequestDto;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/sync")
    public ResponseEntity<UserProfileResponseDto> syncUser() {
        UserProfileResponseDto response = userService.syncUser();
        return new ResponseEntity<UserProfileResponseDto>(response, HttpStatus.OK);
    }

    @PostMapping("/register")
    public ResponseEntity<UserProfileResponseDto> registerUser(@Valid @RequestBody UserRegisterRequestDto request) {
        UserProfileResponseDto response = userService.registerUser(request);
        return new ResponseEntity<UserProfileResponseDto>(response, HttpStatus.CREATED);
    }

    @PatchMapping("/me")
    public ResponseEntity<UserProfileResponseDto> updateUser(@Valid @RequestBody UpdateUserRequestDto request) {
        UserProfileResponseDto response = userService.updateCurrentUser(request);
        return new ResponseEntity<UserProfileResponseDto>(response, HttpStatus.OK);
    }

}
