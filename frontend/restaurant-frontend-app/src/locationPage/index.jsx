import arrow from './arrow.svg';
import {Link, useNavigate, useParams} from "react-router-dom";
import locationImg from '../homepage/location.svg';
import star from './star.svg';
import {useLocations} from "../homepage/api";
import {formatDescription} from "./FormatDescription";
import {useSpecialityDishes} from "./api";
import Feedbacks from "./Feedbacks";

const LocationPage = () => {
  const {id} = useParams();
  const navigate = useNavigate();
  const {data: locations, isLoading, isError} = useLocations();

  const location = locations?.find(loc => loc.id === id);

  const {data: dishes, isDishesError, isDishesLoading} = useSpecialityDishes(id);

  const handleBookClick = () => {
    navigate('/book', {
      state: {locationId: id}
    });
  };

  if (isLoading) return <h2 className='text-h2'>Loading location...</h2>;
  if (isError || !location) return <h2 className='text-h2'>Location not found.</h2>;

  return (
    <div className="w-full bg-neutral-100 px-10 flex flex-col gap-8">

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
                <img src={locationImg} alt="Location Icon"/>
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

      <div className='w-full max-w-[1360px] mx-auto flex flex-col justify-center gap-[64px] mt-[40px]'>

        <div className='w-full flex flex-col justify-center gap-10'>

          <h2 className='text-h2'>Specialty Dishes</h2>

          {isDishesLoading && <p className='text-body-bold'>Loading popular dishes...</p>}
          {isDishesError && <p className='text-body-bold'>Error loading dishes.</p>}

          <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
            {!isDishesLoading && (!dishes || dishes.length === 0) ?
              (<div className='text-body-bold text-nowrap'>There is no specialty dishes for this locations.</div>)
              : dishes?.map((dish) => (
                <div
                  key={dish.id}
                  className='flex flex-col justify-center gap-4 p-6 w-full max-w-[316px] justify-self-center bg-neutral-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)] rounded-[24px]'
                >
                  <div
                    className="w-[196px] h-[196px] self-center rounded-full overflow-hidden shrink-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)]">
                    <img
                      src={dish.imageUrl}
                      alt="Dish"
                      className="w-full h-full object-cover scale-[1.07]"
                    />
                  </div>

                  <div className='flex flex-col gap-1 w-full'>
                    <p className='text-body-bold text-neutral-900'>{dish.name}</p>
                    <div className='flex justify-between'>
                      <span className='text-caption text-neutral-900'>{parseInt(dish.price)} $</span>
                      <span className='text-caption text-neutral-900'>{parseInt(dish.weight)} g</span>
                    </div>
                  </div>
                </div>
              ))}
          </div>

        </div>

        <Feedbacks locationId={id}/>

      </div>

    </div>
  );
};

export default LocationPage;
