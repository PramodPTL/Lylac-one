package com.salesmanager.shop.store.api.v1.user;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.user.User;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.apache.http.auth.AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.shop.store.security.AdminTokenUtil;
import com.salesmanager.shop.store.security.user.JWTUser;
import io.jsonwebtoken.JwtException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import com.salesmanager.shop.store.security.JWTTokenUtil;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Authenticates a User (Administration purpose)
 * @author c.samson
 *
 */
@Controller
@RequestMapping("/api/v1")
@Tag(name = "User authentication Api")
public class AuthenticateUserApi {

	/** v2 ERP sign-in history (plan V1.7). */
	@org.springframework.beans.factory.annotation.Autowired
	private com.lylac.erp.audit.application.SignInRecorder signInRecorder;

	
	private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticateUserApi.class);

    @Value("${authToken.header}")
    private String tokenHeader;

    @Inject
    private AuthenticationManager jwtAdminAuthenticationManager;
    
    @Inject
    private UserDetailsService jwtAdminDetailsService;

    @Inject
    private AdminTokenUtil jwtTokenUtil;

    @Inject
    private UserService userService;

    @Inject
    private com.salesmanager.shop.store.security.SignInThrottle signInThrottle;

	/**
	 * Authenticate a user using username & password
	 * @param authenticationRequest
	 * @param device
	 * @return
	 * @throws AuthenticationException
	 */
    @Operation(summary = "Authenticates an administration user", description = "Returns a JWT token, request is {\"username\":\"admin\",\"password\":\"password\"}")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Authenticated, returns the user id and a JWT token"),
        @ApiResponse(responseCode = "401", description = "Bad credentials"),
        @ApiResponse(responseCode = "404", description = "User not found or authentication failed")
    })
    @RequestMapping(value = "/private/login", method = RequestMethod.POST)
    public ResponseEntity<?> authenticate(@RequestBody @Valid AuthenticationRequest authenticationRequest,
            HttpServletRequest request) throws AuthenticationException {

        // QA-BUG-018: too many wrong passwords lock the account from this address for a while.
        String throttleKey = com.salesmanager.shop.store.security.SignInThrottle.key("admin",
                authenticationRequest.getUsername(), request);
        ResponseEntity<String> locked = signInThrottle.refusal(throttleKey);
        if (locked != null) {
            return locked;
        }

    	//TODO SET STORE in flow
        // Perform the security
    	Authentication authentication = null;
    	try {
    		
	
        		//to be used when username and password are set
        		authentication = jwtAdminAuthenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                authenticationRequest.getUsername(),
                                authenticationRequest.getPassword()
                        )
                );

    	} catch(Exception e) {
    		// A disabled account gets the same answer as a wrong password, so the answer does not
    		// tell anyone which accounts exist.
    		if(e instanceof BadCredentialsException || e instanceof DisabledException) {
    			signInThrottle.failed(throttleKey);
    			signInRecorder.failed(authenticationRequest.getUsername());
    			return new ResponseEntity<>("{\"message\":\"Bad credentials\"}",HttpStatus.UNAUTHORIZED);
    		}
    		LOGGER.error("Error during authentication " + e.getMessage());
    		return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    	}
    	
    	if(authentication == null) {
    		return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    	}

        SecurityContextHolder.getContext().setAuthentication(authentication);

        // Reload password post-security so we can generate token
        final JWTUser userDetails = (JWTUser)jwtAdminDetailsService.loadUserByUsername(authenticationRequest.getUsername());
        
        // The token names the admin's store (ADR 0024); every request checks it against the database.
        final String token;
        try {
            // The stored name, which may differ in letter case from what was typed (QA-BUG-003).
            User user = userService.getByUserName(userDetails.getUsername());
            if (user == null || user.getMerchantStore() == null) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }
            token = jwtTokenUtil.generateToken(userDetails, user.getMerchantStore().getCode());
            signInRecorder.succeeded(user.getAdminName());
        } catch (ServiceException e) {
            LOGGER.error("Could not read the store of " + authenticationRequest.getUsername(), e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }

        signInThrottle.succeeded(throttleKey);
        // Return the token
        return ResponseEntity.ok(new AuthenticationResponse(userDetails.getId(),token));

    }

    @Operation(summary = "Refreshes an administration user JWT token", description = "Reads the current token from the Authorization header (Bearer) and returns a new one")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Returns the user id and the refreshed JWT token"),
        @ApiResponse(responseCode = "400", description = "The token cannot be refreshed")
    })
    @RequestMapping(value = "/auth/refresh", method = RequestMethod.GET)
    public ResponseEntity<AuthenticationResponse> refreshAndGetAuthenticationToken(HttpServletRequest request) {
        String token = JWTTokenUtil.bearerToken(request.getHeader(tokenHeader));
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            String username = jwtTokenUtil.getUsernameFromToken(token);
            JWTUser user = (JWTUser) jwtAdminDetailsService.loadUserByUsername(username);
            if (!user.isEnabled()
                    || !jwtTokenUtil.canTokenBeRefreshedWithGrace(token, user.getLastPasswordResetDate())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            String refreshedToken = jwtTokenUtil.refreshToken(token);
            return ResponseEntity.ok(new AuthenticationResponse(user.getId(), refreshedToken));
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
            // A token from the other realm, a tampered or expired token, or a removed account.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }
    


}
