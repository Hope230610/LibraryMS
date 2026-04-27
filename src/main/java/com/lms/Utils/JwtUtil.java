package com.lms.Utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;

import java.util.Date;
import java.util.Map;

public class JwtUtil {

    /**
     * 生成jwt
     * 使用Hs256算法, 私匙使用固定秘钥
     *
     * @param secretKey jwt秘钥
     * @param ttlMillis jwt过期时间(毫秒)
     * @param claims    设置的信息
     * @return
     */
    public static String getToken(Map<String, Object> claims, String secretKey, long ttlMillis) {

        // 生成JWT的时间
        long expMillis = System.currentTimeMillis() + ttlMillis;
        Date exp = new Date(expMillis);

        return JWT.create()
                .withClaim("claims", claims)
                .withExpiresAt(exp)// 设置过期时间
                .sign(Algorithm.HMAC256(secretKey)); // 使用的签名算法，header部分
    }

    /**
     * Token解密
     * @param secretKey jwt秘钥 此秘钥一定要保留好在服务端, 不能暴露出去, 否则sign就可以被伪造, 如果对接多个客户端建议改造成多个
     * @param token     加密后的token
     * @return
     */
    public static Map<String, Object> parseToken(String secretKey, String token) {
        return JWT.require(Algorithm.HMAC256(secretKey))
                .build()
                .verify(token)
                .getClaim("claims")
                .asMap();
    }

    /**
     * 获取 Token 的过期时间
     */
    public static Date getExpiresAt(String token) {
        return JWT.decode(token).getExpiresAt();
    }
}
