package com.yunshu.zhixue.security;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import com.yunshu.zhixue.common.constant.SecurityConstants;

/**
 * 单端 JWT 认证过滤器：校验签名 / audience / 过期时间 / 黑名单，
 * 通过 {@link LoginUserLoader}（如已实现）装载账号状态、角色与权限。
 *
 * <p>学员端、管理端各注册一个实例（见 {@code SecurityConfig}），实现两套独立登录态。</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final TokenAudience audience;
    private final JwtTokenProvider tokenProvider;
    private final TokenBlacklistService blacklistService;
    private final ObjectProvider<LoginUserLoader> loginUserLoaderProvider;
    private final SecurityErrorWriter errorWriter;

    public JwtAuthenticationFilter(TokenAudience audience,
                                   JwtTokenProvider tokenProvider,
                                   TokenBlacklistService blacklistService,
                                   ObjectProvider<LoginUserLoader> loginUserLoaderProvider,
                                   SecurityErrorWriter errorWriter) {
        this.audience = audience;
        this.tokenProvider = tokenProvider;
        this.blacklistService = blacklistService;
        this.loginUserLoaderProvider = loginUserLoaderProvider;
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            try {
                JwtTokenProvider.ParsedToken parsed = tokenProvider.parse(token, audience);
                if (!SecurityConstants.TOKEN_TYPE_ACCESS.equals(parsed.tokenType())) {
                    throw new JwtException("刷新令牌不能用于访问受保护资源");
                }
                if (blacklistService.isBlacklisted(parsed.jti())) {
                    throw new JwtException("令牌已登出");
                }

                LoginUser loginUser = loadLoginUser(parsed);
                if (loginUser != null && loginUser.isEnabled()) {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (BizException ex) {
                SecurityContextHolder.clearContext();
                errorWriter.write(response, ex.getErrorCode(), ex.getMessage());
                return;
            } catch (JwtException | IllegalArgumentException ex) {
                // 令牌无效：不设置认证信息；受保护接口由 AuthenticationEntryPoint 返回 401，
                // 公开接口继续以匿名身份处理。
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    private LoginUser loadLoginUser(JwtTokenProvider.ParsedToken parsed) {
        LoginUserLoader loader = loginUserLoaderProvider.orderedStream()
                .filter(candidate -> candidate.supports(audience))
                .findFirst()
                .orElse(null);
        if (loader == null) {
            return LoginUser.basic(audience, parsed.userId(), parsed.account());
        }
        LoginUser user = loader.load(audience, parsed.userId(), parsed.account());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!user.isEnabled()) {
            ErrorCode disabled = audience == TokenAudience.ADMIN
                    ? ErrorCode.ADMIN_DISABLED
                    : ErrorCode.STUDENT_DISABLED;
            throw new BizException(disabled);
        }
        return user;
    }

    private static String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(SecurityConstants.TOKEN_HEADER);
        if (header != null && header.startsWith(SecurityConstants.TOKEN_PREFIX)) {
            String token = header.substring(SecurityConstants.TOKEN_PREFIX.length()).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }
}
