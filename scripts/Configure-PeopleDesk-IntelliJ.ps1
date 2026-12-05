$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$jdk = Join-Path $env:USERPROFILE '.jdks\ms-17.0.20.1'
$java = Join-Path $jdk 'bin\java.exe'
$javac = Join-Path $jdk 'bin\javac.exe'
if (!(Test-Path $java) -or !(Test-Path $javac)) { throw 'The configured Microsoft Java 17 JDK was not found at the expected local IntelliJ SDK path.' }

function Get-RandomUrlSafe([int] $Bytes = 32) {
    $buffer = New-Object byte[] $Bytes
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($buffer) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($buffer).TrimEnd('=').Replace('+','A').Replace('/','B')
}
function Read-HiddenText([string] $Prompt, [int] $MinimumLength = 0) {
    while ($true) {
        $secure = Read-Host $Prompt -AsSecureString
        $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
        try { $plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
        finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr); $secure.Dispose() }
        $bytes = [Text.Encoding]::UTF8.GetByteCount($plain)
        if ($plain.Length -ge $MinimumLength -and ($MinimumLength -eq 0 -or $bytes -le 72)) { return $plain }
        Write-Host 'Admin password must be at least 14 characters and no more than 72 UTF-8 bytes. Please try again.'
        $plain = $null
    }
}
function Protect-LocalDirectory([string] $Path) {
    New-Item -ItemType Directory -Path $Path -Force | Out-Null
    $icacls = Join-Path $env:WINDIR 'System32\icacls.exe'
    if (!(Test-Path $icacls)) { throw 'Windows icacls.exe was not found.' }
    $items = @(Get-Item -LiteralPath $Path) + @(Get-ChildItem -LiteralPath $Path -Force -Recurse)
    foreach ($item in $items) {
        if (($item.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) {
            throw 'The local secrets directory contains a reparse point; refusing to change permissions through it.'
        }
    }
    $userSid = [System.Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    foreach ($item in ($items | Sort-Object { $_.FullName.Length })) {
        & $icacls $item.FullName '/reset' | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Could not reset inherited DACL entries on the local secrets path.' }
        & $icacls $item.FullName '/inheritance:r' | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Could not disable inherited DACL entries on the local secrets path.' }
        if ($item.PSIsContainer) {
            $userGrant = "*$($userSid):(OI)(CI)F"
            $systemGrant = '*S-1-5-18:(OI)(CI)F'
        } else {
            $userGrant = "*$($userSid):F"
            $systemGrant = '*S-1-5-18:F'
        }
        & $icacls $item.FullName '/grant:r' $userGrant $systemGrant | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Could not grant secure current-user and SYSTEM access to the local secrets path.' }
        $acl = Get-Acl -LiteralPath $item.FullName
        if (!$acl.AreAccessRulesProtected) { throw 'Local secrets ACL verification failed: inherited access remains enabled.' }
        foreach ($rule in $acl.Access) {
            $ruleSid = $rule.IdentityReference.Translate([System.Security.Principal.SecurityIdentifier]).Value
            if ($rule.IsInherited -or $rule.AccessControlType -ne 'Allow' -or $ruleSid -notin @($userSid, 'S-1-5-18') -or (($rule.FileSystemRights -band [System.Security.AccessControl.FileSystemRights]::FullControl) -ne [System.Security.AccessControl.FileSystemRights]::FullControl)) {
                throw 'Local secrets ACL verification failed: an unexpected access rule is present.'
            }
        }
    }
}

$maven = Join-Path $repo 'hrmsauthservice\pom.xml'
$secretDirectory = Join-Path $env:LOCALAPPDATA 'PeopleDesk\hrms-local'
Protect-LocalDirectory $secretDirectory
$envFile = Join-Path $secretDirectory 'secrets.env'
$values = [ordered]@{}
if (Test-Path -LiteralPath $envFile) {
    foreach ($line in (Get-Content -LiteralPath $envFile)) {
        if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith('#')) { continue }
        $separator = $line.IndexOf('=')
        if ($separator -lt 1) { throw 'The existing local environment file has an invalid line; it was left unchanged.' }
        $name = $line.Substring(0, $separator).Trim()
        $value = $line.Substring($separator + 1)
        if ($name -notmatch '^[A-Za-z_][A-Za-z0-9_]*$') { throw 'The existing local environment file has an invalid variable name; it was left unchanged.' }
        $values[$name] = $value
    }
}
$temp = Join-Path ([IO.Path]::GetTempPath()) ('peopledesk-setup-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $temp | Out-Null
try {
    $classpathFile = Join-Path $temp 'classpath.txt'
    & mvn -q -f $maven dependency:build-classpath "-Dmdep.outputFile=$classpathFile" '-DincludeScope=runtime'
    if ($LASTEXITCODE -ne 0 -or !(Test-Path $classpathFile)) { throw 'Maven could not prepare the local helper classpath. Check Maven dependency access and try again.' }
    $classpath = (Get-Content -LiteralPath $classpathFile -Raw).Trim()

    $hashSource = @'
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
public class PeopleDeskLocalHash {
  public static void main(String[] args) {
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
    String value = System.getenv("PEOPLEDESK_HASH_INPUT");
    if (args.length > 0 && args[0].equals("matches")) {
      System.out.print(encoder.matches(value, System.getenv("PEOPLEDESK_HASH_VALUE")));
      return;
    }
    if (value == null || value.length() < 14 || value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) throw new IllegalArgumentException("Secret length is invalid");
    System.out.print(encoder.encode(value));
  }
}
'@
    $hashFile = Join-Path $temp 'PeopleDeskLocalHash.java'
    Set-Content -LiteralPath $hashFile -Value $hashSource -Encoding Ascii
    & $javac -cp $classpath -d $temp $hashFile
    if ($LASTEXITCODE -ne 0) { throw 'The local BCrypt helper did not compile.' }
    function Get-BCryptHash([string] $Value) {
        $env:PEOPLEDESK_HASH_INPUT = $Value
        try { $result = (& $java -cp "$classpath;$temp" PeopleDeskLocalHash 2>$null | Out-String).Trim() }
        finally { Remove-Item Env:PEOPLEDESK_HASH_INPUT -ErrorAction SilentlyContinue }
        if ($result -notmatch '^\$2[aby]\$12\$[./A-Za-z0-9]{53}$') { throw 'The local BCrypt helper failed to produce a valid hash.' }
        return $result
    }
    function Test-BCryptPair([string] $Value, [string] $Hash) {
        $env:PEOPLEDESK_HASH_INPUT = $Value
        $env:PEOPLEDESK_HASH_VALUE = $Hash
        try { $result = (& $java -cp "$classpath;$temp" PeopleDeskLocalHash matches 2>$null | Out-String).Trim() }
        finally {
            Remove-Item Env:PEOPLEDESK_HASH_INPUT -ErrorAction SilentlyContinue
            Remove-Item Env:PEOPLEDESK_HASH_VALUE -ErrorAction SilentlyContinue
        }
        return $result -eq 'true'
    }

    $rsaSource = @'
import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.util.Base64;
public class PeopleDeskLocalRsa {
  static String pem(String label, byte[] data) {
    String body = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(data);
    return "-----BEGIN " + label + "-----\n" + body + "\n-----END " + label + "-----\n";
  }
  public static void main(String[] args) throws Exception {
    if (args.length > 0 && args[0].equals("generate")) {
      KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(3072);
      KeyPair pair = generator.generateKeyPair();
      Files.writeString(Path.of(args[1]), pem("PRIVATE KEY", pair.getPrivate().getEncoded()));
      Files.writeString(Path.of(args[2]), pem("PUBLIC KEY", pair.getPublic().getEncoded()));
      return;
    }
    try {
      String privatePem = System.getenv("PEOPLEDESK_PRIVATE_PEM").replace("\\n", "\n");
      String publicPem = System.getenv("PEOPLEDESK_PUBLIC_PEM").replace("\\n", "\n");
      String privateBody = privatePem.replaceAll("-----BEGIN [A-Z ]+-----", "").replaceAll("-----END [A-Z ]+-----", "").replaceAll("\\s", "");
      String publicBody = publicPem.replaceAll("-----BEGIN [A-Z ]+-----", "").replaceAll("-----END [A-Z ]+-----", "").replaceAll("\\s", "");
      KeyFactory factory = KeyFactory.getInstance("RSA");
      PrivateKey privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateBody)));
      PublicKey publicKey = factory.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicBody)));
      if (((java.security.interfaces.RSAKey) publicKey).getModulus().bitLength() < 3072) System.exit(2);
      byte[] challenge = "PeopleDesk local key validation".getBytes(java.nio.charset.StandardCharsets.UTF_8);
      Signature signer = Signature.getInstance("SHA256withRSA"); signer.initSign(privateKey); signer.update(challenge);
      byte[] signature = signer.sign();
      Signature verifier = Signature.getInstance("SHA256withRSA"); verifier.initVerify(publicKey); verifier.update(challenge);
      if (!verifier.verify(signature)) System.exit(3);
    } catch (Exception invalid) { System.exit(4); }
  }
}
'@
    $rsaFile = Join-Path $temp 'PeopleDeskLocalRsa.java'
    Set-Content -LiteralPath $rsaFile -Value $rsaSource -Encoding Ascii
    & $javac -d $temp $rsaFile
    if ($LASTEXITCODE -ne 0) { throw 'The local RSA helper did not compile.' }
    $privatePem = [string]$values['JWT_PRIVATE_KEY_PEM']
    $publicPem = [string]$values['JWT_PUBLIC_KEY_PEM']
    $keyPairValid = $false
    if ($privatePem -match '^-----BEGIN PRIVATE KEY-----' -and $publicPem -match '^-----BEGIN PUBLIC KEY-----') {
        $env:PEOPLEDESK_PRIVATE_PEM = $privatePem
        $env:PEOPLEDESK_PUBLIC_PEM = $publicPem
        try { & $java -cp $temp PeopleDeskLocalRsa 2>$null; $keyPairValid = ($LASTEXITCODE -eq 0) }
        finally {
            Remove-Item Env:PEOPLEDESK_PRIVATE_PEM -ErrorAction SilentlyContinue
            Remove-Item Env:PEOPLEDESK_PUBLIC_PEM -ErrorAction SilentlyContinue
        }
    }
    if (!$keyPairValid) {
        $privatePath = Join-Path $temp 'jwt-private.pem'
        $publicPath = Join-Path $temp 'jwt-public.pem'
        & $java -cp $temp PeopleDeskLocalRsa generate $privatePath $publicPath
        if ($LASTEXITCODE -ne 0) { throw 'The local RSA keypair could not be generated.' }
        $privatePem = ((Get-Content -LiteralPath $privatePath -Raw).Trim() -replace "`r?`n", '\n')
        $publicPem = ((Get-Content -LiteralPath $publicPath -Raw).Trim() -replace "`r?`n", '\n')
    }

    $dbUser = [string]$values['DB_USERNAME']
    if ([string]::IsNullOrWhiteSpace($dbUser)) { $dbUser = Read-Host 'Existing local MySQL username (usually root)' }
    if ([string]::IsNullOrWhiteSpace($dbUser)) { throw 'A local MySQL username is required.' }
    if (!$values.Contains('DB_PASSWORD')) { $values['DB_PASSWORD'] = Read-HiddenText 'Existing local MySQL password (input hidden; this will not be changed)' }
    $dbPassword = [string]$values['DB_PASSWORD']
    $adminEmail = [string]$values['BOOTSTRAP_ADMIN_EMAIL']
    $adminHash = [string]$values['BOOTSTRAP_ADMIN_PASSWORD_HASH']
    $adminValid = ![string]::IsNullOrWhiteSpace($adminEmail) -and $adminHash -match '^\$2[aby]\$\d{2}\$[./A-Za-z0-9]{53}$'
    if (!$adminValid) {
    $adminEmail = Read-Host 'Local bootstrap Admin email'
    if ([string]::IsNullOrWhiteSpace($adminEmail)) { throw 'A bootstrap Admin email is required.' }
    $adminPassword = Read-HiddenText 'Choose local bootstrap Admin password (hidden; 14–72 UTF-8 bytes)' 14
    if ([Text.Encoding]::UTF8.GetByteCount($adminPassword) -gt 72) { throw 'Admin password must be no longer than 72 UTF-8 bytes for BCrypt.' }
    $adminHash = Get-BCryptHash $adminPassword
    $adminPassword = $null
    }

    $clientSecret = [string]$values['PAYROLL_SERVICE_CLIENT_SECRET']
    $clientHash = [string]$values['PAYROLL_SERVICE_CLIENT_SECRET_HASH']
    $clientPairValid = $clientSecret -match '^[A-Za-z0-9_-]{32,}$' -and $clientHash -match '^\$2[aby]\$\d{2}\$[./A-Za-z0-9]{53}$'
    if ($clientPairValid) { $clientPairValid = Test-BCryptPair $clientSecret $clientHash }
    if (!$clientPairValid) {
        $clientSecret = Get-RandomUrlSafe 36
        $clientHash = Get-BCryptHash $clientSecret
    }
    $eurekaPassword = [string]$values['EUREKA_PASSWORD']
    if ($eurekaPassword -notmatch '^[A-Za-z0-9_-]{32,}$') { $eurekaPassword = Get-RandomUrlSafe 32 }
    $rateKey = [string]$values['AUTH_RATE_LIMIT_HMAC_KEY']
    if ($rateKey -notmatch '^[A-Za-z0-9_-]{48,}$') { $rateKey = Get-RandomUrlSafe 48 }
    # Only create the new Auth schema. Existing Attendance/Payroll databases and records are untouched.
    $dbSource = @'
import java.sql.*;
public class PeopleDeskAuthDatabase {
  public static void main(String[] args) throws Exception {
    String user = System.getenv("PEOPLEDESK_DB_USER");
    String password = System.getenv("PEOPLEDESK_DB_PASSWORD");
    if (password == null) password = "";
    String options = "?sslMode=DISABLED&allowPublicKeyRetrieval=true";
    try (Connection existing = DriverManager.getConnection("jdbc:mysql://localhost:3306/hrms_auth_db" + options, user, password)) {
      // The schema already exists and this account can connect; preserve it as-is.
    } catch (SQLException missingOrNotAccessible) {
      try (Connection server = DriverManager.getConnection("jdbc:mysql://localhost:3306/" + options, user, password);
           Statement s = server.createStatement()) {
        s.execute("CREATE DATABASE IF NOT EXISTS hrms_auth_db CHARACTER SET utf8mb4");
      }
      try (Connection verified = DriverManager.getConnection("jdbc:mysql://localhost:3306/hrms_auth_db" + options, user, password)) {
        // Confirm that Auth can use the schema without modifying existing records.
      }
    }
  }
}
'@
    $dbFile = Join-Path $temp 'PeopleDeskAuthDatabase.java'
    Set-Content -LiteralPath $dbFile -Value $dbSource -Encoding Ascii
    & $javac -cp $classpath -d $temp $dbFile
    if ($LASTEXITCODE -ne 0) { throw 'The local Auth database helper did not compile.' }
    $env:PEOPLEDESK_DB_USER = $dbUser
    $env:PEOPLEDESK_DB_PASSWORD = $dbPassword
    try { & $java -cp "$classpath;$temp" PeopleDeskAuthDatabase 2>$null; if ($LASTEXITCODE -ne 0) { throw 'Could not connect to local MySQL or create hrms_auth_db. Check the supplied local MySQL account and that MySQL80 is running.' } }
    finally { Remove-Item Env:PEOPLEDESK_DB_USER,Env:PEOPLEDESK_DB_PASSWORD -ErrorAction SilentlyContinue }

    $zone = "http://eureka_local:$eurekaPassword@localhost:8761/eureka/"
    $values = [ordered]@{
        DB_USERNAME = $dbUser; DB_PASSWORD = $dbPassword
        AUTH_DB_USERNAME = $dbUser; AUTH_DB_PASSWORD = $dbPassword
        AUTH_DB_URL = 'jdbc:mysql://localhost:3306/hrms_auth_db'
        EUREKA_USERNAME = 'eureka_local'; EUREKA_PASSWORD = $eurekaPassword; EUREKA_DEFAULT_ZONE = $zone; EUREKA_HOSTNAME = 'localhost'
        JWT_ISSUER_URI = 'http://localhost:8083'; JWT_JWKS_URI = 'http://localhost:8083/oauth2/jwks'; JWT_KEY_ID = 'peopledesk-local-rs256'
        JWT_PRIVATE_KEY_PEM = $privatePem; JWT_PUBLIC_KEY_PEM = $publicPem
        JWT_ALLOWED_AUDIENCES = 'hrms-api,hrms-attendance-api'; JWT_EXPECTED_AUDIENCES = 'hrms-api'
        OIDC_CLIENT_ID = 'peopledesk-react'; OIDC_REDIRECT_URI = 'http://localhost:5173/login/callback'; OIDC_POST_LOGOUT_REDIRECT_URI = 'http://localhost:5173/login'
        AUTH_CORS_ALLOWED_ORIGINS = 'http://localhost:5173'; CORS_ALLOWED_ORIGINS = 'http://localhost:5173'; AUTH_RATE_LIMIT_HMAC_KEY = $rateKey
        PAYROLL_SERVICE_CLIENT_ID = 'payroll-service'; PAYROLL_SERVICE_CLIENT_SECRET = $clientSecret; PAYROLL_SERVICE_CLIENT_SECRET_HASH = $clientHash
        AUTH_TOKEN_URI = 'http://localhost:8083/oauth2/token'; BOOTSTRAP_ADMIN_EMAIL = $adminEmail; BOOTSTRAP_ADMIN_PASSWORD_HASH = $adminHash
        SESSION_COOKIE_SECURE = 'false'; VITE_API_URL = 'http://localhost:8080'; VITE_AUTH_URL = 'http://localhost:8083'
    }
    $envFile = Join-Path $secretDirectory 'secrets.env'
    $lines = foreach ($entry in $values.GetEnumerator()) { "$($entry.Key)=$($entry.Value)" }
    Set-Content -LiteralPath $envFile -Value $lines -Encoding UTF8
    Protect-LocalDirectory $secretDirectory
    foreach ($entry in $values.GetEnumerator()) {
        [Environment]::SetEnvironmentVariable($entry.Key, [string]$entry.Value, 'User')
        [Environment]::SetEnvironmentVariable($entry.Key, [string]$entry.Value, 'Process')
    }
    Write-Output 'Local PeopleDesk environment configured for the current Windows user.'
    Write-Output 'Created hrms_auth_db only if absent; existing business databases and records were not changed.'
    Write-Output 'Environment values are stored in the protected current-user profile and a protected local file; no secret values were printed.'
    Write-Output 'Fully exit IntelliJ IDEA and reopen the existing PeopleDesk project before using the new Run Configurations.'
}
finally {
    $dbPassword = $null; $clientSecret = $null; $privatePem = $null; $adminHash = $null
    Remove-Item -LiteralPath $temp -Recurse -Force -ErrorAction SilentlyContinue
}
