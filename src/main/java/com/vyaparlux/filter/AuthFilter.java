package com.vyaparlux.filter;
import jakarta.servlet.*; import jakarta.servlet.annotation.WebFilter; import jakarta.servlet.http.*; import java.io.IOException;
@WebFilter(urlPatterns={"/app/*","/api/*","/pdf/*","/csv/*","/qr/*"})
public class AuthFilter implements Filter {
 public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
  HttpServletRequest r=(HttpServletRequest)req; HttpServletResponse s=(HttpServletResponse)res;
  s.setHeader("X-Content-Type-Options","nosniff"); s.setHeader("Referrer-Policy","same-origin");
  String path=r.getRequestURI().substring(r.getContextPath().length());
  if(path.equals("/api/login")||path.equals("/api/register")){chain.doFilter(req,res);return;}
  HttpSession session=r.getSession(false);
  if(session==null || session.getAttribute("userId")==null){ if(r.getRequestURI().contains("/api/")){s.setStatus(401);s.setContentType("application/json");s.getWriter().write("{\"error\":\"Authentication required\"}");} else s.sendRedirect(r.getContextPath()+"/login.jsp"); return; }
  if("POST".equalsIgnoreCase(r.getMethod())){String expected=(String)session.getAttribute("csrfToken");String actual=r.getHeader("X-CSRF-Token");if(expected==null||!expected.equals(actual)){s.setStatus(403);s.setContentType("application/json;charset=UTF-8");s.getWriter().write("{\"error\":\"Request security token expired. Reload and try again.\"}");return;}}
  chain.doFilter(req,res);
 }
}
