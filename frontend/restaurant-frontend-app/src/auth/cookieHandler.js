import Cookies from 'js-cookie';

const isSecure = window.location.protocol === 'https:';

export const handleCookie = (data, isLogin = false) => {
  const cookieOptions = {
    secure: isSecure,
    sameSite: 'strict',
    expires: 7
  };

  Cookies.set('accessToken', data.accessToken, cookieOptions);
  Cookies.set('idToken', data.idToken, cookieOptions);

  if (isLogin) {
    Cookies.set('refreshToken', data.refreshToken, cookieOptions);
    Cookies.set('role', data.role, cookieOptions);
    Cookies.set('username', data.username, cookieOptions);
  }
};
