package com.salesmanager.shop.store.security.admin;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.User;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import com.salesmanager.shop.store.security.AdminTokenUtil;
import com.salesmanager.shop.store.security.common.CustomAuthenticationException;
import com.salesmanager.shop.store.security.common.CustomAuthenticationManager;
import static java.util.Optional.ofNullable;
import static org.apache.commons.lang3.StringUtils.removeStart;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

@Component("jwtCustomAdminAuthenticationManager")
public class JWTAdminAuthenticationManager extends CustomAuthenticationManager {

  protected final Log logger = LogFactory.getLog(getClass());
  private static final String BEARER = "Bearer";

  @Inject
  private AdminTokenUtil jwtTokenUtil;

  @Inject
  private UserDetailsService jwtAdminDetailsService;

  @Inject
  private UserService userService;

  @Override
  public Authentication attemptAuthentication(HttpServletRequest request,
      HttpServletResponse response) throws AuthenticationException {

    final String requestHeader = request.getHeader(super.getTokenHeader());// token
    String username = null;
    final String authToken;

    authToken = ofNullable(requestHeader).map(value -> removeStart(value, BEARER)).map(String::trim)
        .orElseThrow(() -> new CustomAuthenticationException("Missing Authentication Token"));

    try {
      username = jwtTokenUtil.getUsernameFromToken(authToken);
    } catch (IllegalArgumentException e) {
      logger.error("an error occured during getting username from token", e);
    } catch (ExpiredJwtException e) {
      logger.warn("the token is expired and not valid anymore", e);
    } catch (JwtException e) {
                // wrong signature or audience: a token of the other role, or one signed with an old secret
                logger.warn("the token was rejected: " + e.getMessage());
    }


    UsernamePasswordAuthenticationToken authentication = null;

    logger.info("checking authentication for user " + username);
    if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {

      // It is not compelling necessary to load the use details from the database. You could also
      // store the information
      // in the token and read it from it. It's up to you ;)
      UserDetails userDetails = this.jwtAdminDetailsService.loadUserByUsername(username);

      // For simple validation it is completely sufficient to just check the token integrity. You
      // don't have to call
      // the database compellingly. Again it's up to you ;)
      if (userDetails != null && userDetails.isEnabled() && jwtTokenUtil.validateToken(authToken, userDetails)
          && storeClaimMatches(authToken, username)) {
        authentication = new UsernamePasswordAuthenticationToken(userDetails, null,
            userDetails.getAuthorities());
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        logger.info("authenticated user " + username + ", setting security context");
        // SecurityContextHolder.getContext().setAuthentication(authentication);
      }
    }

    return authentication;
  }

  /**
   * Lylac-One (ADR 0024): the token's store must be the store the user belongs to now. The
   * database stays the source of truth; a token without the claim, or one issued before the user
   * moved to another store, is refused and the admin signs in again. The store in each request's
   * path is then checked against the same database store by AuthorizationUtils and
   * MerchantStoreArgumentResolver.
   */
  private boolean storeClaimMatches(String authToken, String username) {
    String claimed = jwtTokenUtil.getStoreFromToken(authToken);
    if (claimed == null) {
      logger.warn("admin token without a store claim refused for " + username);
      return false;
    }
    try {
      User user = userService.getByUserName(username);
      MerchantStore store = user == null ? null : user.getMerchantStore();
      if (store != null && claimed.equalsIgnoreCase(store.getCode())) {
        return true;
      }
    } catch (ServiceException e) {
      logger.error("could not read the store of " + username, e);
      return false;
    }
    logger.warn("admin token for store " + claimed + " refused: the user's store differs");
    return false;
  }

  @Override
  public void successfullAuthentication(HttpServletRequest request, HttpServletResponse response,
      Authentication authentication) throws AuthenticationException {
    // TODO Auto-generated method stub

  }

  @Override
  public void unSuccessfullAuthentication(HttpServletRequest request, HttpServletResponse response)
      throws AuthenticationException {
    // TODO Auto-generated method stub

  }

}
