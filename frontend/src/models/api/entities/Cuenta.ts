import BaseEntity from '../core/_BaseEntity'

export default interface Cuenta extends BaseEntity {
  alias: string
  moneda: string
  saldoBase: number
  tipo: 'AHORRO' | 'CORRIENTE'
}
