import InputTemplate from '../input-template';
import {UseValidation} from './useValidation';
import { useSignIn } from "./api";
import { Link } from 'react-router-dom';

const SignIn = () => {
  const {
    register,
    handleSubmit,
    setError,
    errors,
    dirtyFields,
    isValid,
  } = UseValidation();

  const { mutate: submitSignIn, isPending } = useSignIn(setError);

  return (
    <div className="flex flex-col w-[496px] gap-16 leading-8">

      {/* Title */}
      <div>
        <p className="text-block-title text-neutral-900 uppercase">
          WELCOME BACK
        </p>
        <h2 className="text-h2 font-medium text-neutral-900">
          Sign In to Your Account
        </h2>
      </div>

      {/* Form */}
      <form className="flex flex-col gap-6 w-full" id='login-inputs' onSubmit={handleSubmit(submitSignIn)}>
        <InputTemplate
          label='Email'
          type='email'
          placeholder='Enter your Email'
          helperText="e.g. username@domain.com"
          error={errors.email}
          isValid={!errors.email && dirtyFields.email}
          {...register('email')}
        />

        <div className="flex flex-col">
          <InputTemplate
            label="Password"
            type="password"
            placeholder="Enter your Password"
            helperText={''}
            error={errors.password}
            isValid={!errors.password && dirtyFields.password}
            {...register('password')}
          />

          {/* TODO: Change <span> to <Link to="/reset-password"> */}
          <span className="text-link text-blue-400 cursor-pointer underline">
              Forgot password?
            </span>
        </div>

      </form>

      <div className="flex flex-col gap-4">
        <button
          className={`${!isValid || isPending ? 'bg-neutral-400' : 'bg-green-200 hover:bg-green-300 cursor-pointer'} w-full py-2 px-4 h-[56px] text-neutral-0 rounded-lg text-button font-bold`}
          type='submit'
          form='login-inputs'
          disabled={isPending}
        >
          {isPending ? 'Signing In...' : 'Sign In'}
        </button>

        {/* Sign up redirect */}
        <p className="text-caption text-neutral-900">
          Don't have an account?
          <Link to='/auth/sign-up' className="text-blue-400 font-bold cursor-pointer underline ml-1">
              Create an Account
          </Link>
        </p>
      </div>

    </div>
  );
};

export default SignIn;
