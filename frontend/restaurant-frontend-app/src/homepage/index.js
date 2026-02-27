import { useSignOut } from "../auth/sign-out";

const Homepage = () => {
  const { mutate: submitSignOut } = useSignOut();

  return (
    <div className="flex min-h-screen w-full max-w-[1440px] mx-auto bg-neutral-100 flex-col justify-center items-center gap-5">
      <h2 className='text-h2'>This is homepage</h2>
      <button className='bg-green-200 w-[200px] py-2 px-4 h-[56px] text-neutral-0 rounded-lg text-button font-bold cursor-pointer'
        onClick={submitSignOut}>
        Sign Out
      </button>
    </div>
  );
};

export default Homepage;
