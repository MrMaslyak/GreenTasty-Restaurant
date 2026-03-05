import React from 'react';
import profile from './profile.svg';
import signOut from './signOut.svg';
import Cookies from "js-cookie";
import { parseJWT } from "./parseJWT";
import { useSignOut } from "../../auth/sign-out";

const ProfileMenu = () => {
  const { mutate: submitSignOut } = useSignOut();
  const rawRole = Cookies.get('role');
  const formattedRole = rawRole.charAt(0).toUpperCase() + rawRole.slice(1).toLowerCase();

  return (
    <div className="absolute top-[150%] right-0 bg-neutral-0 rounded-[8px] p-6 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)] z-50 flex flex-col gap-4 cursor-default">

      <div className="flex flex-col w-fill gap-1">
        <span className="text-body-bold text-neutral-900 whitespace-nowrap">
          {Cookies.get('username')} ({formattedRole})
        </span>
        <span className="text-caption text-neutral-900 whitespace-nowrap">
          {parseJWT(Cookies.get('idToken')).email}
        </span>
      </div>

      <div className="w-full h-px bg-neutral-200 shrink-0"></div>

      <button className="flex items-center h-[32px] gap-3 py-1 text-neutral-900 hover:text-green-200">
        <img src={profile} alt='User Profile Link'/>
        <span className="text-button-light">My Profile</span>
      </button>

      <button className="flex items-center h-[32px] gap-3 py-1 text-neutral-900 hover:text-green-200"
      onClick={submitSignOut}>
        <img src={signOut} alt='Sign Out Button'/>
        <span className="text-button-light">Sign Out</span>
      </button>

    </div>
  );
};

export default ProfileMenu;
