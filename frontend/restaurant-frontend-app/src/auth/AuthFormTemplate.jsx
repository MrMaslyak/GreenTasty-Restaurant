import logo from './logo.svg';

const AuthFormTemplate = ({ children }) => {
  return (
    <div className="flex min-h-screen w-full max-w-[1440px] mx-auto bg-neutral-100">

      <div className="flex-1 flex flex-col justify-center items-center">
        {children}
      </div>

      <div className="flex-1 flex flex-col justify-center items-center relative">
        <p className="font-bold text-[80px] leading-none text-center">
          <span className="text-green-200">Green </span>
          <span className="text-neutral-900">& Tasty</span>
        </p>
        <img className="h-auto mt-8" src={logo} alt='Restaurant logo'/>
      </div>

    </div>
  );
};

export default AuthFormTemplate;
