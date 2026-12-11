import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

public class ManifestSigner
{
    public static void main(String[] args) throws Exception
    {
        if (args.length == 2 && args[0].equals("keygen"))
        {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();

            Files.write(Paths.get(args[1]),
                Base64.getEncoder().encode(pair.getPrivate().getEncoded()));

            java.security.interfaces.RSAPublicKey pub =
                (java.security.interfaces.RSAPublicKey) pair.getPublic();

            System.out.println("MODULUS=" + Base64.getEncoder().encodeToString(pub.getModulus().toByteArray()));
            System.out.println("EXPONENT=" + Base64.getEncoder().encodeToString(pub.getPublicExponent().toByteArray()));
        }
        else if (args.length == 2 && args[0].equals("pub"))
        {
            byte[] privateBytes = Base64.getDecoder().decode(
                new String(Files.readAllBytes(Paths.get(args[1])), StandardCharsets.US_ASCII).trim());
            java.security.interfaces.RSAPrivateCrtKey key =
                (java.security.interfaces.RSAPrivateCrtKey) KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(privateBytes));

            byte[] modulus = key.getModulus().toByteArray();

            int offset = modulus.length > 1 && modulus[0] == 0 ? 1 : 0;

            System.out.println("MODULUS=" + Base64.getEncoder().encodeToString(
                java.util.Arrays.copyOfRange(modulus, offset, modulus.length)));
            System.out.println("EXPONENT=" + Base64.getEncoder().encodeToString(
                key.getPublicExponent().toByteArray()));
        }
        else if (args.length == 4 && args[0].equals("sign"))
        {
            byte[] privateBytes = Base64.getDecoder().decode(
                new String(Files.readAllBytes(Paths.get(args[2])), StandardCharsets.US_ASCII).trim());
            PrivateKey privateKey = KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(privateBytes));

            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(Files.readAllBytes(Paths.get(args[1])));

            Files.write(Paths.get(args[3]),
                Base64.getEncoder().encode(signature.sign()));
        }
        else
        {
            throw new IllegalArgumentException("Usage: keygen <private-out> | sign <manifest> <private> <sig-out>");
        }
    }
}
