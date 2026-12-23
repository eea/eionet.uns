<%@ page import="com.eurodyn.uns.web.filters.EionetCASFilter" %>
<%@ page import="com.eurodyn.uns.web.filters.EULoginCASFilter" %>
<%@ page import="com.eurodyn.uns.web.filters.DashboardCookie" %>
<% session.invalidate(); %>
<% DashboardCookie.remove(request, response); // the browser no longer remembers the user after a logout %>
<% if(EULoginCASFilter.checkEULoginCookie(request)) {
    EULoginCASFilter.attachEULoginCookie(response,false);
    response.sendRedirect(EULoginCASFilter.getCASLogoutURL(request));
} else {
    EionetCASFilter.attachEionetLoginCookie(response,false);
    response.sendRedirect(EionetCASFilter.getCASLogoutURL(request));
}%>