package com.example.backend.controller;

import com.example.backend.annotation.OperationLog;
import com.example.backend.common.PageParams;
import com.example.backend.common.Result;
import com.example.backend.dto.UserRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.Role;
import com.example.backend.entity.Permission;
import com.example.backend.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@CrossOrigin(origins = "*")
public class UserController {

    @Autowired
    private UserService userService;

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('user:query')")
    public Result<Map<String, Object>> getUserList(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {

        PageParams pp = PageParams.normalize(page, size);
        return Result.success(userService.list(keyword, status, pp));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('user:query')")
    public Result<User> getUserById(@PathVariable Long id) {
        User user = userService.findById(id);
        if (user == null) {
            return Result.error("用户不存在");
        }
        return Result.success(user);
    }

    @PostMapping
    @OperationLog(module = "用户管理", action = "新增用户", bizType = "user")
    @PreAuthorize("hasAuthority('user:add')")
    public Result<User> createUser(@RequestBody UserRequest request) {
        User user = request.toUser();
        boolean success = userService.createUser(user, request.getRoleIds());
        if (success) {
            return Result.success(user);
        } else {
            return Result.error("创建用户失败");
        }
    }

    @PutMapping("/{id}")
    @OperationLog(module = "用户管理", action = "编辑用户", bizType = "user", bizNo = "#id")
    @PreAuthorize("hasAuthority('user:edit')")
    public Result<User> updateUser(@PathVariable Long id, @RequestBody UserRequest request) {
        User user = userService.findById(id);
        if (user == null) {
            return Result.error("用户不存在");
        }

        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        if (request.getPassword() != null && !request.getPassword().isEmpty()) {
            user.setPassword(request.getPassword());
        } else {
            user.setPassword(null);
        }
        user.setPhone(request.getPhone());
        user.setRealName(request.getRealName());
        user.setStatus(request.getStatus() != null ? request.getStatus() : 1);

        boolean success = userService.updateUser(user, request.getRoleIds());
        if (success) {
            return Result.success(user);
        } else {
            return Result.error("更新用户失败");
        }
    }

    @DeleteMapping("/{id}")
    @OperationLog(module = "用户管理", action = "删除用户", bizType = "user", bizNo = "#id")
    @PreAuthorize("hasAuthority('user:delete')")
    public Result<Void> deleteUser(@PathVariable Long id) {
        boolean success = userService.deleteUser(id);
        if (success) {
            return Result.success(null);
        } else {
            return Result.error("删除用户失败");
        }
    }

    @DeleteMapping("/{id}/dingtalk-bind")
    @OperationLog(module = "用户管理", action = "解除钉钉绑定", bizType = "user", bizNo = "#id")
    @PreAuthorize("hasAuthority('user:edit')")
    public Result<Void> unbindDingtalk(@PathVariable Long id) {
        userService.clearDingtalkBind(id);
        return Result.success(null);
    }

    @GetMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('user:query')")
    public Result<List<Role>> getUserRoles(@PathVariable Long id) {
        List<Role> roles = userService.getUserRoles(id);
        return Result.success(roles);
    }

    @GetMapping("/{id}/permissions")
    @PreAuthorize("hasAuthority('user:query')")
    public Result<List<Permission>> getUserPermissions(@PathVariable Long id) {
        List<Permission> permissions = userService.getUserPermissions(id);
        return Result.success(permissions);
    }

    @PostMapping("/{userId}/assign-roles")
    @OperationLog(module = "用户管理", action = "分配角色", bizType = "user", bizNo = "#userId")
    @PreAuthorize("hasAuthority('user:edit')")
    public Result<Void> assignRoles(@PathVariable Long userId, @RequestBody List<Long> roleIds) {
        User user = userService.findById(userId);
        if (user == null) {
            return Result.error("用户不存在");
        }

        user.setPassword(null);
        boolean success = userService.updateUser(user, roleIds);
        if (success) {
            return Result.success(null);
        } else {
            return Result.error("分配角色失败");
        }
    }

    @GetMapping("/{userId}/check-permission/{permissionCode}")
    @PreAuthorize("hasAuthority('user:query')")
    public Result<Boolean> checkPermission(@PathVariable Long userId, @PathVariable String permissionCode) {
        boolean hasPermission = userService.hasPermission(userId, permissionCode);
        return Result.success(hasPermission);
    }
}
