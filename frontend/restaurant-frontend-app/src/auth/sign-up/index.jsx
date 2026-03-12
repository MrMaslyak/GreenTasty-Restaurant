import InputTemplate from "../input-template";
import { UseValidation } from "./useValidation";
import { useSignUp } from "./api";
import { Link } from 'react-router-dom';

const SignUp = () => {
  const {
    register,
    handleSubmit,
    errors,
    dirtyFields,
    passwordRequirements,
    strength,
    isValid,
    setError,
  } = UseValidation();

  const { mutate: submitSignUp, isPending } = useSignUp(setError);

  return (
    <div className="flex flex-col w-[496px] gap-16 leading-8">

      {/* Title */}
      <div>
        <p className="text-block-title text-neutral-900 uppercase">
          LET'S GET YOU STARTED
        </p>
        <h2 className="text-h2 font-medium text-neutral-900">
          Create an Account
        </h2>
      </div>

      {/* Form */}
      <form className="flex flex-col gap-6 w-full" id='register-inputs' onSubmit={handleSubmit(submitSignUp)}>
        <div className="flex gap-4">
          <InputTemplate
            label='First Name'
            placeholder='Enter your First Name'
            helperText="e.g. Jonson"
            error={errors.firstName}
            isValid={!errors.firstName && dirtyFields.firstName}
            {...register('firstName')}
          />
          <InputTemplate
            label='Last Name'
            placeholder='Enter your Last Name'
            helperText="e.g. Doe"
            error={errors.lastName}
            isValid={!errors.lastName && dirtyFields.lastName}
            {...register('lastName')}
          />
        </div>

        <InputTemplate
          label='Email'
          type='email'
          placeholder='Enter your Email'
          helperText="e.g. username@domain.com"
          error={errors.email}
          isValid={!errors.email && dirtyFields.email}
          {...register('email')}
        />

        <InputTemplate
          label="Password"
          type="password"
          placeholder="Enter your Password"
          helperText={passwordRequirements}
          isPrimaryPassword={true}
          strength={strength}
          error={errors.password}
          isValid={!errors.password && dirtyFields.password}
          {...register('password')}
        />

        <InputTemplate
          label='Confirm New Password'
          type='password'
          placeholder='Confirm New Password'
          helperText="Confirm password must match new password"
          error={errors.confirmPassword}
          isValid={!errors.confirmPassword && dirtyFields.confirmPassword}
          {...register('confirmPassword')}
        />
      </form>

      {/* Actions */}
      <div className="flex flex-col gap-4">
        <button
          className={`${!isValid || !isPending ? 'bg-neutral-400' : 'bg-green-200 hover:bg-green-300  cursor-pointer'} w-full py-2 px-4 h-[56px] text-neutral-0 rounded-lg text-button font-bold`}
          type='submit'
          form='register-inputs'
          disabled={isPending}
        >
          {isPending ? 'Creating Account...' : 'Create an Account'}
        </button>
        <p className="text-caption text-neutral-900">
          Already have an account? {/* TODO Add <Link> */}
          <Link to='/auth/sign-in' className="text-blue-400 font-bold cursor-pointer underline">Login</Link> instead
        </p>
      </div>

    </div>
  );
};

export default SignUp;
