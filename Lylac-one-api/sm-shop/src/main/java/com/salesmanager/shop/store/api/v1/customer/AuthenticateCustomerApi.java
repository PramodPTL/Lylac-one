package com.salesmanager.shop.store.api.v1.customer;

import com.salesmanager.core.model.customer.CustomerStore.LinkSource;
import com.salesmanager.core.business.services.customer.CustomerStoreService;
import java.util.Date;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.apache.http.auth.AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.store.api.exception.ErrorEntity;
import com.salesmanager.shop.store.api.exception.ResourceNotFoundException;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacade;
import com.salesmanager.shop.store.controller.store.facade.StoreFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.shop.store.security.CustomerSessionCookie;
import com.salesmanager.shop.store.security.CustomerTokenUtil;
import com.salesmanager.shop.store.security.PasswordRequest;
import com.salesmanager.shop.store.security.user.JWTUser;
import io.jsonwebtoken.JwtException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import com.salesmanager.shop.store.security.JWTTokenUtil;
import com.salesmanager.shop.utils.AuthorizationUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Customer authentication resource (Customer Authentication Api)")
public class AuthenticateCustomerApi {

    @Inject
    private com.salesmanager.shop.store.security.SignInThrottle signInThrottle;

    
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticateCustomerApi.class);

    @Value("${authToken.header}")
    private String tokenHeader;

    @Inject
    private AuthenticationManager jwtCustomerAuthenticationManager;

    @Inject
    private CustomerTokenUtil jwtTokenUtil;

    @Inject
    private UserDetailsService jwtCustomerDetailsService;

    @Inject
    private com.salesmanager.core.business.services.customer.CustomerService customerService;
    
    @Inject
    private CustomerFacade customerFacade;
    
    @Inject
    private StoreFacade storeFacade;

    @Inject
    private CustomerStoreService customerStoreService;

    @Autowired
    AuthorizationUtils authorizationUtils;
    
    @Autowired
    private UserFacade userFacade;

    @Inject
    private CustomerSessionCookie sessionCookie;

    /**
     * Create new customer for a given MerchantStore, then authenticate that customer
     */
    @RequestMapping( value={"/customer/register"}, method=RequestMethod.POST, produces ={ "application/json" })
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registers a customer to the application", description = "Used as self-served operation")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
    @ResponseBody
    public ResponseEntity<?> register(
    		@Valid @RequestBody PersistableCustomer customer, 
			@Parameter(hidden = true) MerchantStore merchantStore,
			@Parameter(hidden = true) Language language,
			HttpServletRequest request, HttpServletResponse response) throws Exception {


            customer.setUserName(customer.getEmailAddress());

            // Answer each mistake with a status the storefront can explain (plan module 2.3).
            // These used to reach the generic handler and come back as 500.
            if (customer.getUserName() == null) {
                return registrationError(HttpStatus.BAD_REQUEST, "Email address is required");
            }
            // QA-BUG-008: an address that is not an email, or a repeat password that differs,
            // used to open the account anyway.
            if (!EMAIL.matcher(customer.getUserName().trim()).matches()) {
                return registrationError(HttpStatus.BAD_REQUEST, "Email address is not valid");
            }
            if (customer.getRepeatPassword() != null && !customer.getRepeatPassword().equals(customer.getPassword())) {
                return registrationError(HttpStatus.BAD_REQUEST, "Passwords do not match");
            }
            if (customer.getBilling() == null || customer.getBilling().getCountry() == null) {
                return registrationError(HttpStatus.BAD_REQUEST, "Requires customer Country code");
            }
			if(customerFacade.checkIfUserExists(customer.getUserName(),  merchantStore)) {
				return registrationError(HttpStatus.CONFLICT, "This email address is already registered");
			}
            
            customerFacade.registerCustomer(customer, merchantStore, language);
            
            // Perform the security
            Authentication authentication = null;
            try {
                
                authentication = jwtCustomerAuthenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                customer.getUserName(),
                                customer.getPassword()
                        )
                );
                
            } catch(Exception e) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }
            
            if(authentication == null) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }

            SecurityContextHolder.getContext().setAuthentication(authentication);

            // Reload password post-security so we can generate token
            final JWTUser userDetails = (JWTUser)jwtCustomerDetailsService.loadUserByUsername(customer.getUserName());
            final String token = jwtTokenUtil.generateToken(userDetails);

            // Return the token, or put it in the session cookie (ADR 0024)
            return signedIn(customer.getId(), token, request, response);

        
    }

    private static final java.util.regex.Pattern EMAIL = java.util.regex.Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static ResponseEntity<ErrorEntity> registrationError(HttpStatus status, String message) {
        ErrorEntity error = new ErrorEntity();
        error.setErrorCode(String.valueOf(status.value()));
        error.setMessage(message);
        return ResponseEntity.status(status).body(error);
    }

    /**
     * Authenticate a customer using username & password. One account works at every store
     * (ADR 0017): signing in at a store links the account to it, so that store's admins see the
     * customer. The ?store= parameter names that store; defaults to DEFAULT if omitted.
     * @param authenticationRequest
     * @param merchantStore — resolved from ?store= query param (see MerchantStoreArgumentResolver)
     * @throws AuthenticationException
     */
    @RequestMapping(value = "/customer/login", method = RequestMethod.POST, produces ={ "application/json" })
    @Operation(summary = "Authenticates a customer to the application", description = "Customer can authenticate after registration, request is {\"username\":\"admin\",\"password\":\"password\"}. Use ?store=STORE_CODE to scope login to a pharmacy.")
    @Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")),
			@Parameter(name = "lang", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "en")) })
    @ResponseBody
    public ResponseEntity<?> authenticate(@RequestBody @Valid AuthenticationRequest authenticationRequest,
            @Parameter(hidden = true) MerchantStore merchantStore,
            @Parameter(hidden = true) Language language,
            HttpServletRequest request, HttpServletResponse response) throws AuthenticationException {

        // QA-BUG-018: too many wrong passwords lock the account from this address for a while.
        String throttleKey = com.salesmanager.shop.store.security.SignInThrottle.key("customer",
                authenticationRequest.getUsername(), request);
        ResponseEntity<String> locked = signInThrottle.refusal(throttleKey);
        if (locked != null) {
            return locked;
        }

        // Perform the security
        Authentication authentication = null;
        try {

                //to be used when username and password are set
                authentication = jwtCustomerAuthenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                authenticationRequest.getUsername(),
                                authenticationRequest.getPassword()
                        )
                );

        } catch(BadCredentialsException unn) {
        	signInThrottle.failed(throttleKey);
        	return new ResponseEntity<>("{\"message\":\"Bad credentials\"}",HttpStatus.UNAUTHORIZED);
        } catch(Exception e) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
        
        if(authentication == null) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        // Reload password post-security so we can generate token
        // todo create one for social
        final JWTUser userDetails = (JWTUser)jwtCustomerDetailsService.loadUserByUsername(authenticationRequest.getUsername());
        
        final String token = jwtTokenUtil.generateToken(userDetails);

        customerStoreService.link(customerFacade.getCustomerByUserName(authenticationRequest.getUsername(), merchantStore),
                merchantStore, LinkSource.SIGN_IN);

        signInThrottle.succeeded(throttleKey);
        // Return the token, or put it in the session cookie (ADR 0024)
        return signedIn(userDetails.getId(), token, request, response);
    }

    /**
     * Lylac-One (ADR 0024): a client that sends {@code X-Session: cookie} gets the token in the
     * httpOnly session cookie and a CSRF token in the body. Others get the token in the body.
     */
    private ResponseEntity<AuthenticationResponse> signedIn(Long id, String token,
            HttpServletRequest request, HttpServletResponse response) {
        if (!sessionCookie.requested(request)) {
            return ResponseEntity.ok(new AuthenticationResponse(id, token));
        }
        Date expires = jwtTokenUtil.getExpirationDateFromToken(token);
        AuthenticationResponse body = new AuthenticationResponse(id, null);
        body.setCsrfToken(sessionCookie.issue(response, token, expires));
        body.setExpires(expires.getTime());
        return ResponseEntity.ok(body);
    }

    /**
     * Signs the customer out: removes the session cookie (ADR 0024) and, when the request carries a
     * valid customer token (the bearer header or the session cookie), raises the customer's token
     * version so that every token issued to them so far stops working (audit SEC-03). Answers 204
     * whether or not there was a session or a token.
     */
    @RequestMapping(value = "/customer/logout", method = RequestMethod.POST)
    @Operation(summary = "Signs the customer out", description = "Removes the httpOnly session cookie and ends every token issued to the customer so far")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = JWTTokenUtil.bearerToken(request.getHeader(tokenHeader));
        if (token == null) {
            token = sessionCookie.token(request);
        }
        if (token != null) {
            try {
                String username = jwtTokenUtil.getUsernameFromToken(token);
                JWTUser user = (JWTUser) jwtCustomerDetailsService.loadUserByUsername(username);
                if (jwtTokenUtil.validateToken(token, user)) {
                    customerService.revokeTokens(user.getId());
                }
            } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
                // nothing to end: not a valid customer token
            }
        }
        sessionCookie.clear(response);
        return ResponseEntity.noContent().build();
    }

    @RequestMapping(value = "/auth/customer/refresh", method = RequestMethod.GET, produces ={ "application/json" })
    public ResponseEntity<?> refreshToken(HttpServletRequest request, HttpServletResponse response) {
        String token = JWTTokenUtil.bearerToken(request.getHeader(tokenHeader));
        if (token == null) {
            // Cookie session (ADR 0024)
            token = CustomerSessionCookie.acceptedToken(request);
        }
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            String username = jwtTokenUtil.getUsernameFromToken(token);
            JWTUser user = (JWTUser) jwtCustomerDetailsService.loadUserByUsername(username);
            if (!jwtTokenUtil.canTokenBeRefreshed(token, user.getLastPasswordResetDate())
                    || !jwtTokenUtil.hasCurrentVersion(token, user)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            String refreshedToken = jwtTokenUtil.refreshToken(token);
            return signedIn(user.getId(), refreshedToken, request, response);
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
            // A token from the other realm, a tampered or expired token, or a removed account.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }
    
    

    @RequestMapping(value = "/auth/customer/password", method = RequestMethod.POST, produces ={ "application/json" })
    @Operation(summary = "Changes the signed-in customer's password", description = "Body {\"username\", \"current\", \"password\", \"repeatPassword\"}; username must be the signed-in customer. Requires authentication")
    public ResponseEntity<?> changePassword(@RequestBody @Valid PasswordRequest passwordRequest, HttpServletRequest request) {


        // Only the signed-in customer's own password can be changed (plan module 2.2).
        java.security.Principal principal = request.getUserPrincipal();
        if (principal == null || !principal.getName().equals(passwordRequest.getUsername())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        try {
            
            MerchantStore merchantStore = storeFacade.getByCode(request);

            Customer customer = customerFacade.getCustomerByUserName(passwordRequest.getUsername(), merchantStore);
            
            if(customer == null){
                return ResponseEntity.notFound().build();
            }
            
            //need to validate if password matches
            if(!customerFacade.passwordMatch(passwordRequest.getCurrent(), customer)) {
              throw new ResourceNotFoundException("Username or password does not match");
            }
            
            if(!passwordRequest.getPassword().equals(passwordRequest.getRepeatPassword())) {
              throw new ResourceNotFoundException("Both passwords do not match");
            }
            
            customerFacade.changePassword(customer, passwordRequest.getPassword());           
            return ResponseEntity.ok(Void.class);
            
        } catch(Exception e) {
            return ResponseEntity.badRequest().body("Exception when reseting password "+e.getMessage());
        }
    }
}
