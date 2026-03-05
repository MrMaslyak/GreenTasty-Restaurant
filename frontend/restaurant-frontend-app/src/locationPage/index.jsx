import arrow from './arrow.svg';
import {Link, useParams} from "react-router-dom";
import locationImg from '../homepage/location.svg';
import star from './star.svg';
import bgImage from '../homepage/loc.jpg';
import dishImg from "../homepage/dish.jpg";
import SortDropdown from "./SortDropdown";
import paginationArrow from './paginationArrow.svg';
import customer from './customer.png';
import {useLocations} from "../homepage/api";
import {formatDescription} from "./FormatDescription";
import {useSpecialityDishes} from "./api";

const LocationPage = () => {
  const { id } = useParams();
  const {data: locations, isLoading, isError} = useLocations();

  const location = locations?.find(loc => loc.id === id);

  const { data: dishes, isDishesError, isDishesLoading } = useSpecialityDishes(id);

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

          <button className='h-[56px] w-full rounded-lg py-2 px-4 bg-green-200 text-neutral-0 text-button'>
            Book a Table
          </button>

        </div>

        <img src={bgImage} alt="Location" className='w-full h-[504px] rounded-[25px] object-cover'/>

      </div>

      <div className='w-full max-w-[1360px] mx-auto flex flex-col justify-center gap-[64px] mt-[40px]'>

        <div className='w-full flex flex-col justify-center gap-10'>

          <h2 className='text-h2'>Specialty Dishes</h2>

          {isDishesLoading && <p className='text-body-bold'>Loading popular dishes...</p>}
          {isDishesError && <p className='text-body-bold'>Error loading dishes.</p>}

          <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
            {!isDishesLoading && (!dishes || dishes.length === 0) ?
              (<div className='text-body-bold'>The is no specialty dishes for this locations.</div>)
              : dishes?.map((dish) => (
              <div
                key={dish.id}
                className='flex flex-col justify-center gap-4 p-6 w-full max-w-[316px] justify-self-center bg-neutral-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)] rounded-[24px]'
              >
                <div
                  className="w-[196px] h-[196px] self-center rounded-full overflow-hidden shrink-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)]">
                  <img
                    src={dishImg}
                    alt="Fresh Strawberry Mint Salad"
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

        <div className='flex flex-col justify-center gap-10'>

          <h2 className='text-h2'>Customer Reviews</h2>

          <div className='flex flex-col justify-center gap-6'>

            <div className='flex items-center justify-between w-full'>

              <div className='flex items-center gap-4 border-b border-neutral-200'>

                <button className='text-h3 text-green-200 border-b border-green-200 py-2 hover:text-green-200'>Service</button>
                <button className='text-h3 text-neutral-900 py-2 hover:text-green-200'>Cuisine experience</button>

              </div>

              <div className='flex items-center gap-4'>
                <span className='text-body-bold'>Sort by:</span>

                <SortDropdown />
              </div>

            </div>

            <div className='flex flex-col items-center justify-center gap-6 w-full'>

              <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
                {Array.from({ length: 4 }).map((_, index) => (
                  <div className='flex flex-col items-center justify-center w-[316px] h-[324px] rounded-[24px] bg-neutral-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)]'>
                    <div className='flex gap-[13px] p-6 w-full'>
                      <img src={customer} alt="Customer Avatar" className='object-cover rounded-full w-[60px] h-[60px]'/>

                      <div className='flex gap-4'>
                        <div className='flex flex-col gap-[7px]'>
                          <span className='text-body-bold'>David</span>
                          <span className='text-caption text-neutral-400'>Aug 6, 2024</span>
                        </div>

                        <div className='flex gap-1'>
                          {Array.from({ length: 5 }).map((_, index) => (
                            <img src={star} alt="Star Icon" className='w-4 h-4'/>
                          ))}
                        </div>
                      </div>

                    </div>

                    <div className='p-6 pt-0 w-full flex items-center justify-center gap-2'>
                      <p className='text-body'>
                        Absolutely loved this restaurant! The outdoor terrace was perfect for a relaxing evening, and the menu had so many fresh, healthy options. I’m vegetarian, and it’s great to see so many plant-based dishes with authentic Georgian flavors. Definitely coming back soon!
                      </p>
                    </div>
                  </div>
                ))}
              </div>

              <div className='flex items-center justify-center gap-2'>
                { Array.from({ length: 4 }).map((_, index) => (
                  <button key={index} className='text-body border-b-2 border-green-200 pb-1 w-7'>{index+1}</button>
                ))}

                <button>
                  <img src={paginationArrow} alt="Pagination Arrow"/>
                </button>
              </div>

            </div>

          </div>

        </div>

      </div>

    </div>
  );
};

export default LocationPage;