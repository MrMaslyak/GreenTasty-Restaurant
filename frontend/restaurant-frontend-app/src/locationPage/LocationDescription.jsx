import { Link, useNavigate } from "react-router-dom";
import { formatDescription } from "./FormatDescription";
import locationIcon from '../homepage/location.svg';
import star from './star.svg';
import arrow from './arrow.svg';

const LocationDescription = ({ location }) => {
  const navigate = useNavigate();

  const handleBookClick = () => {
    navigate('/book', {
      state: { locationId: location.id }
    });
  };

  return (
    <>
      <div className='mt-[10px] w-full max-w-[1360px] mx-auto flex items-center gap-2'>
        <Link to='/' className='text-body text-neutral-600 hover:text-neutral-900'>Main page</Link>
        <img src={arrow} alt="Arrow Icon"/>
        <span className='text-body-bold'>{location.address}</span>
      </div>

      <div className='w-full max-w-[1360px] mx-auto flex items-center gap-20'>

        <div className='flex flex-col justify-center gap-10'>

          <div className='flex flex-col justify-center gap-6'>
            <h1 className='text-h1 text-green-200'>Green & Tasty</h1>

            <div className='flex items-center justify-between w-full'>
              <div className='flex items-center gap-2'>
                <img src={locationIcon} alt="Location Icon"/>
                <span className='text-body-bold '>{location.address}</span>
              </div>

              <div className='flex items-center gap-1'>
                <span className='text-body-bold'>{location.rating}</span>
                <img src={star} alt="Star Icon"/>
              </div>
            </div>

            {formatDescription(location.description)}
          </div>

          <button
            onClick={handleBookClick}
            className='h-[56px] w-full rounded-lg py-2 px-4 bg-green-200 text-neutral-0 text-button hover:bg-green-300'>
            Book a Table
          </button>

        </div>

        <img src={location.imageUrl} alt="Location" className='w-full h-[504px] rounded-[25px] object-cover'/>
      </div>
    </>
  );
};

export default LocationDescription;
