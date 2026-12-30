/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestStateBenefit

import api.controllers.validators.RulesValidator
import api.controllers.validators.resolvers.*
import api.models.domain.TaxYear
import api.models.errors.*
import cats.data.Validated
import cats.data.Validated.Invalid
import cats.implicits.catsSyntaxTuple5Semigroupal
import v1.createTestStateBenefit.model.request.*
import v1.createTestStateBenefit.model.request.BenefitType.{bereavementAllowance, otherStateBenefits, statePension}

import java.time.LocalDate

object CreateTestStateBenefitRulesValidator extends RulesValidator[CreateTestStateBenefitRequestData] {

  private val taxDeductionNotAllowedBenefitTypes: Set[BenefitType] = Set(statePension, bereavementAllowance, otherStateBenefits)

  override def validateBusinessRules(parsed: CreateTestStateBenefitRequestData): Validated[Seq[MtdError], CreateTestStateBenefitRequestData] = {
    val body: CreateTestStateBenefitRequestBody = parsed.body

    (
      resolveEnum(BenefitType.parser, BenefitTypeFormatError.withPath("/benefitType"))(body.benefitType),
      ResolveIsoDate(body.startDate, StartDateFormatError.withPath("/startDate")),
      ResolveIsoDate(body.endDate, EndDateFormatError.withPath("/endDate")),
      ResolveParsedNumber()(body.amount, "/amount"),
      ResolveParsedNumber(min = -99999999999.99)(body.taxPaid, "/taxPaid")
    ).mapN((benefitType, startDate, endDate, _, _) => (benefitType, startDate, endDate))
      .andThen { (benefitType, startDate, endDate) =>
        combine(
          validateEndNotBeforeStart(startDate, endDate),
          validateStartDate(startDate, parsed.taxYear),
          validateEndDate(endDate, parsed.taxYear),
          validateTaxPaid(benefitType, body.taxPaid)
        )
      }
      .onSuccess(parsed)
  }

  private def validateEndNotBeforeStart(startDate: LocalDate, endDate: Option[LocalDate]): Validated[Seq[MtdError], Unit] =
    endDate match {
      case Some(end) if end.isBefore(startDate) => Invalid(List(RuleEndBeforeStartDateError))
      case _                                    => valid
    }

  private def validateStartDate(startDate: LocalDate, taxYear: TaxYear): Validated[Seq[MtdError], Unit] =
    if (startDate.isAfter(taxYear.endDate)) Invalid(List(RuleStartDateAfterTaxYearEndError.withPath("/startDate"))) else valid

  private def validateEndDate(endDate: Option[LocalDate], taxYear: TaxYear): Validated[Seq[MtdError], Unit] =
    endDate match {
      case Some(end) if end.isBefore(taxYear.startDate) => Invalid(List(RuleEndDateBeforeTaxYearStartError.withPath("/endDate")))
      case _                                            => valid
    }

  private def validateTaxPaid(benefitType: BenefitType, taxPaid: Option[BigDecimal]): Validated[Seq[MtdError], Unit] =
    if (taxPaid.isDefined && taxDeductionNotAllowedBenefitTypes.contains(benefitType)) {
      Invalid(List(RuleTaxDeductionNotAllowedError.withPath("/taxPaid")))
    } else {
      valid
    }

}
