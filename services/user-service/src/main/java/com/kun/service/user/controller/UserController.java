package com.kun.service.user.controller;

import com.kun.common.core.result.Result;
import com.kun.common.oss.template.OssTemplate;
import com.kun.service.user.dto.req.*;
import com.kun.service.user.dto.resp.RefreshTokenRespDTO;
import com.kun.service.user.dto.resp.UserLoginRespDTO;
import com.kun.service.user.dto.resp.UserProfileQueryRespDTO;
import com.kun.service.user.dto.resp.UserRegisterRespDTO;
import com.kun.service.user.service.UserService;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final OssTemplate ossTemplate;

    @PostMapping("/register")
    public Result<UserRegisterRespDTO> register(@RequestBody UserRegisterReqDTO userRegisterReqDTO) {
        UserRegisterRespDTO userRegisterRespDTO = userService.register(userRegisterReqDTO);
        return Result.success(userRegisterRespDTO);
    }

    @PostMapping("/login")
    public Result<UserLoginRespDTO> login(@RequestBody UserLoginReqDTO userLoginReqDTO) {
        UserLoginRespDTO userLoginRespDTO = userService.login(userLoginReqDTO);
        return Result.success(userLoginRespDTO);
    }

    @PostMapping("/refresh-token")
    public Result<RefreshTokenRespDTO> refreshToken(
            @Parameter(description = "刷新凭证 RefreshToken") @RequestBody RefreshTokenReqDTO refreshTokenReqDTO) {
        RefreshTokenRespDTO refreshTokenRespDTO = userService.refreshToken(refreshTokenReqDTO.getRefreshToken());
        return Result.success(refreshTokenRespDTO);
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        userService.logout();
        return Result.success();
    }

    @PostMapping("/password")
    public Result<Void> changePassword(@RequestBody ChangePasswordReqDTO changePasswordReqDTO) {
        userService.changePassword(changePasswordReqDTO);
        return Result.success();
    }

    @GetMapping("/profile")
    public Result<UserProfileQueryRespDTO> queryUserProfile() {
        UserProfileQueryRespDTO userProfileQueryRespDTO = userService.queryUserProfile();
        return Result.success(userProfileQueryRespDTO);
    }

    @PutMapping("/profile")
    public Result<Void> updateUserProfile(@RequestBody UserProfileUpdateReqDTO userProfileUpdateReqDTO) {
        userService.updateUserProfile(userProfileUpdateReqDTO);
        return Result.success();
    }

    @PostMapping("/sso/ticket")
    public Result<String> createSsoTicket() {
        String ticket = userService.createSsoTicket();
        return Result.success(ticket);
    }

    @PostMapping("/sso/exchange")
    public Result<UserLoginRespDTO> exchangeSsoTicket(@RequestBody SsoExchangeReqDTO reqDTO) {
        UserLoginRespDTO respDTO = userService.exchangeSsoTicket(reqDTO);
        return Result.success(respDTO);
    }

    private static final long MAX_FILE_SIZE = 2 * 1024 * 1024; // 2MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    @PostMapping("/avatar/upload")
    public Result<String> uploadCover(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return Result.fail("上传文件不能为空");
        }
        // 2. 校验文件大小 (不超过 2MB)
        if (file.getSize() > MAX_FILE_SIZE) {
            return Result.fail("图片大小不能超过 2MB");
        }
        // 3. 校验文件后缀名
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            return Result.fail("上传文件缺少后缀名");
        }
        String suffix = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(suffix)) {
            return Result.fail("仅支持 JPG、PNG、WEBP 格式的图片");
        }
        // 4. (推荐) 校验 MIME 类型，防止恶意修改文件后缀上传
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            return Result.fail("非法图片格式");
        }
        // 5. 规划 OSS 存储路径并上传
        String objectName = "avatar/" + UUID.randomUUID().toString().replace("-", "") + suffix;
        String fileUrl = ossTemplate.uploadFile(objectName, file.getInputStream());
        return Result.success(fileUrl);
    }

}
