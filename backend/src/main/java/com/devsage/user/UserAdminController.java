package com.devsage.user;

import com.devsage.common.ApiException;
import com.devsage.user.UserDtos.UpdateUserRequest;
import com.devsage.user.UserDtos.UserView;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/users")
public class UserAdminController {

    private final UserRepository users;

    public UserAdminController(UserRepository users) {
        this.users = users;
    }

    @GetMapping
    public List<UserView> list() {
        return users.findAll(Sort.by("username")).stream().map(UserView::of).toList();
    }

    @PatchMapping("/{id}")
    @Transactional
    public UserView update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest req) {
        User user = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
        if (req.role() != null) user.setRole(req.role());
        if (req.team() != null) user.setTeam(req.team().isBlank() ? null : req.team().trim().toLowerCase());
        if (req.enabled() != null) user.setEnabled(req.enabled());
        return UserView.of(user);
    }
}
