import {__test__transformJesusName} from '../src/contexts/JesusNameContext';

describe('JesusNameContext', () => {
  it('finds Jesus name variants in any casing and keeps capitals and lowercase', () => {
    expect(__test__transformJesusName('Jesosy', 'jesoa')).toBe('Jesoa');
    expect(__test__transformJesusName('JESOSY', 'jesoa')).toBe('JESOA');
    expect(__test__transformJesusName('jesosy', 'jesoa')).toBe('jesoa');
    expect(__test__transformJesusName('JeSoSy', 'jesoa')).toBe('Jesoa');

    expect(__test__transformJesusName('Jesoa', 'jesosy')).toBe('Jesosy');
    expect(__test__transformJesusName('JESOA', 'jesosy')).toBe('JESOSY');
    expect(__test__transformJesusName('JeSoA', 'jesosy')).toBe('Jesosy');

    expect(__test__transformJesusName('JESOA AVY ANY NAZARETA', 'jesosy')).toBe('JESOSY AVY ANY NAZARETA');
  });

  it('does not replace inside other words', () => {
    expect(__test__transformJesusName('AnaranaJesosyTest', 'jesoa')).toBe('AnaranaJesosyTest');
    expect(__test__transformJesusName('JesosyTest', 'jesoa')).toBe('JesosyTest');
    expect(__test__transformJesusName('TestJesoa', 'jesosy')).toBe('TestJesoa');
  });
});
