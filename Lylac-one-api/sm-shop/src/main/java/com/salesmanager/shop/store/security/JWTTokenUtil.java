package com.salesmanager.shop.store.security;

import java.io.Serializable;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;

import com.salesmanager.shop.store.security.user.JWTUser;
import com.salesmanager.shop.utils.DateUtil;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Used for managing token based authentication for customer and user.
 *
 * <p>Customer and admin tokens are signed with separate secrets and carry their own audience
 * (ADR 0015). Use {@link CustomerTokenUtil} or {@link AdminTokenUtil}; a token issued by one is
 * rejected by the other.
 * @author c.samson
 *
 */
public abstract class JWTTokenUtil implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	
	
	    static final int GRACE_PERIOD = 200;
	
	
	
	 	static final String CLAIM_KEY_USERNAME = "sub";
	    static final String CLAIM_KEY_AUDIENCE = "aud";
	    static final String CLAIM_KEY_CREATED = "iat";

	    static final String AUDIENCE_UNKNOWN = "unknown";
	    static final String AUDIENCE_API = "api";
	    static final String AUDIENCE_WEB = "web";
	    static final String AUDIENCE_MOBILE = "mobile";
	    static final String AUDIENCE_TABLET = "tablet";


	    /** HS512 key made from the realm's secret, which must be at least 64 bytes (ADR 0015). */
	    private final transient SecretKey key;

	    private final String audience;

	    @Value("${jwt.expiration}")
	    private Long expiration;

	    protected JWTTokenUtil(byte[] secret, String audience) {
	        this.key = Keys.hmacShaKeyFor(secret.clone());
	        this.audience = audience;
	    }

	    public String getUsernameFromToken(String token) {
	        return getClaimFromToken(token, Claims::getSubject);
	    }

	    public Date getIssuedAtDateFromToken(String token) {
	        return getClaimFromToken(token, Claims::getIssuedAt);
	    }

	    public Date getExpirationDateFromToken(String token) {
	        return getClaimFromToken(token, Claims::getExpiration);
	    }

	    /** The token's audience. Our tokens carry exactly one (jjwt 0.12+ reads "aud" as a set). */
	    public String getAudienceFromToken(String token) {
	        return getClaimFromToken(token, claims -> {
	            Set<String> audiences = claims.getAudience();
	            return audiences == null || audiences.isEmpty() ? null : audiences.iterator().next();
	        });
	    }

	    public <T> T getClaimFromToken(String token, Function<Claims, T> claimsResolver) {
	        final Claims claims = getAllClaimsFromToken(token);
	        return claimsResolver.apply(claims);
	    }

	    private Claims getAllClaimsFromToken(String token) {
	        return Jwts.parser()
	                .verifyWith(key)
	                .requireAudience(audience)
	                .build()
	                .parseSignedClaims(token)
	                .getPayload();
	    }

	    private Boolean isTokenExpired(String token) {
	        final Date expiration = getExpirationDateFromToken(token);
	        return expiration.before(DateUtil.getDate());
	    }
	    
	    private Boolean isTokenExpiredWithGrace(String token) {
	            Date expiration = getExpirationDateFromToken(token);
	            expiration = addSeconds(expiration,GRACE_PERIOD);
	            return expiration.before(DateUtil.getDate());
	    }

	    private Boolean isCreatedBeforeLastPasswordReset(Date created, Date lastPasswordReset) {
	        return (lastPasswordReset != null && created.before(lastPasswordReset));
	    }
	    
	    private Boolean isCreatedBeforeLastPasswordResetWithGrace(Date created, Date lastPasswordReset) {
	        return (lastPasswordReset != null && created.before(addSeconds(lastPasswordReset,GRACE_PERIOD)));
	    }
	    
	    private Date addSeconds(Date date, Integer seconds) {
	      Calendar cal = Calendar.getInstance();
	      cal.setTime(date);
	      cal.add(Calendar.SECOND, seconds);
	      return cal.getTime();
	    }

	    private String generateAudience() {
	        return audience;
	    }

	    private Boolean ignoreTokenExpiration(String token) {
	        String audience = getAudienceFromToken(token);
	        return (AUDIENCE_TABLET.equals(audience) || AUDIENCE_MOBILE.equals(audience));
	    }

	    public String generateToken(UserDetails userDetails) {
	        Map<String, Object> claims = new HashMap<>();
	        return doGenerateToken(claims, userDetails.getUsername(), generateAudience());
	    }

	    /** A token with extra claims, such as the admin's store (ADR 0024). */
	    protected String generateToken(UserDetails userDetails, Map<String, Object> extraClaims) {
	        Map<String, Object> claims = new HashMap<>(extraClaims);
	        return doGenerateToken(claims, userDetails.getUsername(), generateAudience());
	    }

	    private String doGenerateToken(Map<String, Object> claims, String subject, String audience) {
	        final Date createdDate = DateUtil.getDate();
	        final Date expirationDate = calculateExpirationDate(createdDate);

	        return Jwts.builder()
	                .claims(claims)
	                .subject(subject)
	                // single(): written as a plain string, as jjwt 0.8 did, so older clients read it the same way
	                .audience().single(audience)
	                .issuedAt(createdDate)
	                .expiration(expirationDate)
	                .signWith(key, Jwts.SIG.HS512)
	                .compact();
	    }
	    
	    /**
	     * Like {@link #canTokenBeRefreshed(String, Date)}, but a token that expired less than
	     * {@link #GRACE_PERIOD} seconds ago may still be refreshed.
	     */
	    public Boolean canTokenBeRefreshedWithGrace(String token, Date lastPasswordReset) {
	        final Date created = getIssuedAtDateFromToken(token);
	        return !isCreatedBeforeLastPasswordReset(created, lastPasswordReset)
	                && (!isTokenExpiredWithGrace(token) || ignoreTokenExpiration(token));
	    }

	    /**
	     * Takes the token out of an Authorization header value. Accepts "Bearer &lt;token&gt;"
	     * and, for older clients, the bare token. Returns null when there is no token.
	     */
	    public static String bearerToken(String header) {
	        if (header == null) {
	            return null;
	        }
	        String value = header.trim();
	        if (value.regionMatches(true, 0, "Bearer ", 0, "Bearer ".length())) {
	            value = value.substring("Bearer ".length()).trim();
	        }
	        return value.isEmpty() ? null : value;
	    }

	    public Boolean canTokenBeRefreshed(String token, Date lastPasswordReset) {
	        final Date created = getIssuedAtDateFromToken(token);
	        return !isCreatedBeforeLastPasswordReset(created, lastPasswordReset)
	                && (!isTokenExpired(token) || ignoreTokenExpiration(token));
	    }

	    public String refreshToken(String token) {
	        final Date createdDate = DateUtil.getDate();
	        final Date expirationDate = calculateExpirationDate(createdDate);

	        final Claims claims = getAllClaimsFromToken(token);

	        // Claims are read-only since jjwt 0.12: copy them, then set the new dates.
	        return Jwts.builder()
	                .claims(claims)
	                .audience().single(audience)
	                .issuedAt(createdDate)
	                .expiration(expirationDate)
	                .signWith(key, Jwts.SIG.HS512)
	                .compact();
	    }

	    public Boolean validateToken(String token, UserDetails userDetails) {
	        JWTUser user = (JWTUser) userDetails;
	        final String username = getUsernameFromToken(token);
	        final Date created = getIssuedAtDateFromToken(token);
	        //final Date expiration = getExpirationDateFromToken(token);
	        
	        boolean usernameEquals = username.equals(user.getUsername());
	        boolean isTokenExpired = isTokenExpired(token);
	        boolean isTokenCreatedBeforeLastPasswordReset = isCreatedBeforeLastPasswordReset(created, user.getLastPasswordResetDate());
	        
	        return (

	        		usernameEquals && !isTokenExpired && !isTokenCreatedBeforeLastPasswordReset
	        );
	    }

	    private Date calculateExpirationDate(Date createdDate) {
	        return new Date(createdDate.getTime() + expiration * 1000);
	    }

}
