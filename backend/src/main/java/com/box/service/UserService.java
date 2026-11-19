package com.box.service;

import com.box.dto.UserCreateDTO;
import com.box.entity.UserProfile;

import java.util.List;

public interface UserService {

    List<UserProfile> all();

    Long create(UserCreateDTO dto);
}
