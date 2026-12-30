package util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 口令哈希工具（G6 整改：明文口令 -> 加盐哈希）
 *
 * 存储格式：pbkdf2$<算法>$<迭代次数>$<盐Base64>$<摘要Base64>
 *   例：pbkdf2$sha256$120000$yW7b...$9Fk...
 *
 * 说明：
 * 1. 使用 JDK 自带的 PBKDF2（SecretKeyFactory），不引入第三方库，符合 javax 基线；
 *    优先 PBKDF2WithHmacSHA256，JDK 不支持时降级 PBKDF2WithHmacSHA1，算法名写入哈希串，升级环境后旧口令仍可校验。
 * 2. 每个账号独立随机盐（SecureRandom，16 字节），同一口令不会产生相同哈希。
 * 3. 校验使用 MessageDigest.isEqual 常量时间比较，避免时序侧信道。
 * 4. 兼容历史明文数据：verify() 对非 pbkdf2 前缀的记录按明文比较，
 *    登录成功后由 LoginServlet 调用 needsUpgrade() 判断并就地升级为哈希（惰性迁移）。
 */
public final class PasswordUtil {

    /** 哈希串前缀，用于区分是否已加密 */
    public static final String PREFIX = "pbkdf2$";

    private static final int ITERATIONS = 120_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALGORITHM = pickAlgorithm();

    private PasswordUtil() {
    }

    /** 选择当前 JVM 可用的 PBKDF2 算法 */
    private static String pickAlgorithm() {
        for (String name : new String[]{"PBKDF2WithHmacSHA256", "PBKDF2WithHmacSHA1"}) {
            try {
                SecretKeyFactory.getInstance(name);
                return name.endsWith("SHA256") ? "sha256" : "sha1";
            } catch (Exception ignored) {
                // 继续尝试下一个
            }
        }
        throw new IllegalStateException("当前 JDK 不支持 PBKDF2");
    }

    /** 当前使用的算法标识（sha256 / sha1），写入文档用 */
    public static String algorithm() {
        return ALGORITHM;
    }

    /** 生成加盐哈希 */
    public static String hash(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("口令不能为空");
        }
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] derived = pbkdf2(rawPassword, salt, ITERATIONS, KEY_BITS);
        return PREFIX + ALGORITHM + "$" + ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derived);
    }

    /**
     * 校验口令
     *
     * @param rawPassword 用户输入的明文
     * @param stored      数据库中的值（可能是哈希，也可能是历史明文）
     */
    public static boolean verify(String rawPassword, String stored) {
        if (rawPassword == null || stored == null || stored.isEmpty()) {
            return false;
        }
        if (!stored.startsWith(PREFIX)) {
            // 历史明文口令：常量时间比较，随后由调用方触发升级
            return MessageDigest.isEqual(
                    rawPassword.getBytes(StandardCharsets.UTF_8),
                    stored.getBytes(StandardCharsets.UTF_8));
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 5) {
            return false;
        }
        try {
            String algo = parts[1];
            int iterations = Integer.parseInt(parts[2]);
            byte[] salt = Base64.getDecoder().decode(parts[3]);
            byte[] expected = Base64.getDecoder().decode(parts[4]);
            // 按记录中的算法校验，JDK 升级/降级后旧口令仍可用
            String jdkName = "sha1".equals(algo) ? "PBKDF2WithHmacSHA1" : "PBKDF2WithHmacSHA256";
            byte[] actual = pbkdf2(rawPassword, salt, iterations, expected.length * 8, jdkName);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    /** 该记录是否仍是旧格式（明文或迭代次数过低），需要就地升级 */
    public static boolean needsUpgrade(String stored) {
        if (stored == null || !stored.startsWith(PREFIX)) {
            return true;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 5) {
            return true;
        }
        try {
            return Integer.parseInt(parts[2]) < ITERATIONS || !ALGORITHM.equals(parts[1]);
        } catch (NumberFormatException e) {
            return true;
        }
    }

    /** 口令强度规则：至少 8 位，且不能是纯数字的弱口令（如 12345678） */
    public static String checkStrength(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 8) {
            return "密码长度至少 8 位";
        }
        if (rawPassword.matches("\\d+")) {
            return "密码不能全部是数字";
        }
        return null;
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations, int keyBits) {
        return pbkdf2(password, salt, iterations, keyBits, "sha256".equals(ALGORITHM)
                ? "PBKDF2WithHmacSHA256" : "PBKDF2WithHmacSHA1");
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations, int keyBits, String jdkAlgorithm) {
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(jdkAlgorithm);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, keyBits);
            try {
                return factory.generateSecret(spec).getEncoded();
            } finally {
                spec.clearPassword();
            }
        } catch (Exception e) {
            throw new IllegalStateException("口令哈希计算失败: " + e.getMessage(), e);
        }
    }
}
