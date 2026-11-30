package com.nexops.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.entity.SysMenu;
import com.nexops.entity.SysRole;
import com.nexops.entity.SysUser;
import com.nexops.mapper.SysMenuMapper;
import com.nexops.mapper.SysRoleMapper;
import com.nexops.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + username);
        }
        List<SysRole> roleList = roleMapper.selectRolesByUserId(user.getId());
        List<String> roleCodes = roleList.stream()
                .map(SysRole::getRoleCode)
                .collect(Collectors.toList());

        String dataScope = resolveDataScope(roleList);

        List<SysMenu> menus = menuMapper.selectMenusByUserId(user.getId());
        Set<String> perms = menus.stream()
                .map(SysMenu::getPermCode)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());

        return new LoginUser(user, roleCodes, perms, dataScope);
    }

    private String resolveDataScope(List<SysRole> roles) {
        String scope = "SELF";
        for (SysRole r : roles) {
            if ("ALL".equals(r.getDataScope())) {
                return "ALL";
            }
            if ("DEPT".equals(r.getDataScope())) {
                scope = "DEPT";
            }
        }
        return scope;
    }
}
